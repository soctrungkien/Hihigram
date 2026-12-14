package xyz.nextalone.nagram.helper

import android.os.SystemClock
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.UserConfig
import org.telegram.messenger.UserObject
import org.telegram.tgnet.TLRPC
import tw.nekomimi.nekogram.NekoConfig
import xyz.nextalone.nagram.NaConfig
import xyz.nextalone.nagram.config.BuildKeys
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * A display-only fallback, never a Telegram premium flag or a mutation of a remote User.
 * Reads are public and independent of the publishing/Local Premium switches.
 * The service documents neither deletion nor expiry: clearing/expiry is local only.
 */
object HihigramEmojiStatusHelper {
    private const val MAX_RESPONSE_BYTES = 4096L
    private const val MAX_CACHE_ENTRIES = 512
    private const val MAX_READS_IN_FLIGHT = 4
    private const val MAX_PENDING_READS = 128
    private const val READ_DEMAND_TTL_MS = 60 * 1000L
    private const val MAX_READS_PER_MINUTE = 30
    private const val CACHE_TTL_MS = 5 * 60 * 1000L
    private const val MIN_READ_INTERVAL_MS = 250L
    private const val MIN_PUBLISH_INTERVAL_MS = 15 * 1000L
    private const val MAX_PUBLISH_ATTEMPTS = 5
    private const val MAX_BACKOFF_MS = 15 * 60 * 1000L

    private val lock = Any()
    private data class CacheEntry(
        var documentId: Long? = null,
        var expiresAt: Long = 0,
        var retryAt: Long = 0,
        var failures: Int = 0
    )
    private data class Owner(val account: Int, val uid: Long, val loginTime: Int, val epoch: Long)
    private class Publication(val owner: Owner, var documentId: Long, var until: Int?) {
        var revision = 0L
        var attempts = 0
        var retryAt = 0L
        var published = false
    }
    private class PublishAttempt(val publication: Publication) {
        val revision = publication.revision
        val documentId = publication.documentId
        val until = publication.until
        var call: Call? = null
    }

    private val cache = object : LinkedHashMap<Long, CacheEntry>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, CacheEntry>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }
    private val reads = HashMap<Long, Call>()
    private val pendingReads = LinkedHashMap<Long, Long>()
    private var readPumpAt = Long.MAX_VALUE
    private var readWindowStart = 0L
    private var readsThisWindow = 0
    private var nextReadAt = 0L
    private var readCooldownUntil = 0L
    private var readFailures = 0
    private val epochs = LongArray(UserConfig.MAX_ACCOUNT_COUNT)
    private val queuedRefreshes = arrayOfNulls<Owner>(UserConfig.MAX_ACCOUNT_COUNT)
    private val lastDisplayRefresh = LongArray(UserConfig.MAX_ACCOUNT_COUNT)
    private val publications = arrayOfNulls<Publication>(UserConfig.MAX_ACCOUNT_COUNT)
    private var publishing: PublishAttempt? = null
    private var nextPublishAt = 0L
    private var pumpAt = Long.MAX_VALUE
    private val localExpiries = HashMap<Long, Int>()
    private val pendingInvalidations = HashSet<Long>()
    private var invalidationQueued = false

    // A dedicated client has no URL/error logging interceptors. In particular a publish
    // URL must never be logged, redirected to another host, or retried transparently.
    private val client by lazy {
        OkHttpClient.Builder()
            .dispatcher(Dispatcher().apply {
                maxRequests = MAX_READS_IN_FLIGHT + 1
                maxRequestsPerHost = MAX_READS_IN_FLIGHT + 1
            })
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .cache(null)
            .addInterceptor { chain ->
                val attempt = chain.request().tag(PublishAttempt::class.java)
                // Revalidate on the network thread too, after any dispatcher delay.
                if (attempt != null && !isCurrentAttempt(attempt)) {
                    throw IOException("Shared emoji publication cancelled")
                }
                chain.proceed(chain.request())
            }
            .build()
    }
    private val publishingKey by lazy { BuildKeys.TG_BADGE_EMOJI_APIKEY.trim() }

    @JvmStatic
    /** Publishing is always on when Local Premium is on; the old manual toggle was removed. */
    fun isPublishingEnabled(): Boolean = NekoConfig.localPremium.Bool()

    @JvmStatic
    fun isPublishingConfigured(): Boolean = publishingKey.isNotEmpty() && publishingKey.length <= 1024

    /** Settings should use this rather than only writing the ConfigItem. */
    @JvmStatic
    fun setPublishingEnabled(account: Int, enabled: Boolean) {
        if (account !in 0 until UserConfig.MAX_ACCOUNT_COUNT) return
        NaConfig.hihigramEmojiStatus.setConfigBool(enabled)
        onSettingsChanged(account)
    }

    /** Also call after changing Local Premium. The preference is global, the owner is not. */
    @JvmStatic
    fun onSettingsChanged(account: Int) {
        queueRefresh(account, true)
        AndroidUtilities.runOnUIThread {
            discardIneligiblePublications()
            for (i in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
                val user = UserConfig.getInstance(i).getCurrentUser() ?: continue
                invalidate(user.id)
            }
            schedulePump(0)
        }
    }

    /** Called only on natural display, after UserObject has checked the real status. */
    @JvmStatic
    fun getDocumentId(user: TLRPC.User?): Long? {
        if (user == null || user.id <= 0 || user.bot || UserObject.isDeleted(user)) return null
        // Never resurrect an owner's old server copy after local clearing, expiry or opt-out.
        if (LocalPremiumStatusHelper.isLocalUser(user.id)) return null
        val real = UserObject.getEmojiStatusDocumentId(user.emoji_status)
        if (real != null && real != 0L) return null
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            val entry = cache[user.id]
            if (entry?.documentId != null && now < entry.expiresAt) return entry.documentId
        }
        queueRead(user.id, now)
        return null
    }

    internal fun onOwnStatusDisplayed(uid: Long) {
        for (account in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
            if (UserConfig.getInstance(account).getClientUserId() == uid) queueRefresh(account, false, uid)
        }
    }

    internal fun onLocalStatusChanged(account: Int, uid: Long) {
        queueRefresh(account, true, uid)
        invalidate(uid)
    }

    /** MessagesController.cleanup must invalidate a reused account slot before callbacks. */
    @JvmStatic
    fun onAccountCleanup(account: Int) {
        if (account !in 0 until UserConfig.MAX_ACCOUNT_COUNT) return
        synchronized(lock) {
            epochs[account]++
            queuedRefreshes[account] = null
            lastDisplayRefresh[account] = 0
            localExpiries.remove(UserConfig.getInstance(account).getClientUserId())
            publications[account]?.let { localExpiries.remove(it.owner.uid) }
            publications[account] = null
            if (publishing?.publication?.owner?.account == account) publishing?.call?.cancel()
            // Public data is not account-specific, but old display callbacks need not survive logout.
            reads.values.forEach { it.cancel() }
            reads.clear()
            pendingReads.clear()
            AndroidUtilities.cancelRunOnUIThread(readPump)
            readPumpAt = Long.MAX_VALUE
        }
        AndroidUtilities.runOnUIThread {
            rescheduleExpiry()
            schedulePump(0)
        }
    }

    private fun currentOwner(account: Int): Owner? {
        if (account !in 0 until UserConfig.MAX_ACCOUNT_COUNT) return null
        val config = UserConfig.getInstance(account)
        val user = config.getCurrentUser() ?: return null
        if (user.id <= 0 || !config.isClientActivated || config.getClientUserId() != user.id) return null
        return Owner(account, user.id, config.loginTime, synchronized(lock) { epochs[account] })
    }

    private fun isOwnerCurrent(owner: Owner): Boolean = currentOwner(owner.account) == owner

    private fun queueRefresh(account: Int, force: Boolean, expectedUid: Long? = null) {
        val owner = currentOwner(account) ?: return
        if (expectedUid != null && owner.uid != expectedUid) return
        synchronized(lock) {
            val now = SystemClock.elapsedRealtime()
            if (!force && now - lastDisplayRefresh[account] < 1000L) return
            if (queuedRefreshes[account] == owner) return
            lastDisplayRefresh[account] = now
            queuedRefreshes[account] = owner
        }
        AndroidUtilities.runOnUIThread {
            synchronized(lock) {
                if (queuedRefreshes[account] !== owner) return@runOnUIThread
                queuedRefreshes[account] = null
            }
            if (isOwnerCurrent(owner)) refresh(owner)
        }
    }

    private fun eligible(owner: Owner): Boolean {
        if (!isOwnerCurrent(owner) || !NekoConfig.localPremium.Bool() ||
            !isPublishingEnabled() || !isPublishingConfigured()
        ) return false
        val user = UserConfig.getInstance(owner.account).getCurrentUser() ?: return false
        // Do not use isPremium()/isPremiumOrLocal(): this must be Telegram's actual flag.
        if (user.id != owner.uid || user.premium) return false
        val real = UserObject.getEmojiStatusDocumentId(user.emoji_status)
        return real == null || real == 0L
    }

    private fun refresh(owner: Owner) {
        val data = LocalPremiumStatusHelper.getActiveData(owner.account, owner.uid)
        synchronized(lock) {
            if (NekoConfig.localPremium.Bool() && data?.until != null && data.until != 0) {
                localExpiries[owner.uid] = data.until!!
                while (localExpiries.size > UserConfig.MAX_ACCOUNT_COUNT) {
                    localExpiries.remove(localExpiries.keys.first())
                }
            } else {
                localExpiries.remove(owner.uid)
            }
            if (!eligible(owner) || data == null) {
                discardPublication(owner.account)
            } else {
                val documentId = data.documentId ?: return
                val old = publications[owner.account]
                if (old == null || old.owner != owner) {
                    discardPublication(owner.account)
                    publications[owner.account] = Publication(owner, documentId, data.until)
                } else if (old.documentId != documentId || old.until != data.until) {
                    // Keep an in-flight write serialized. Its stale response cannot acknowledge
                    // this revision, and the newest selection will be sent after it completes.
                    old.revision++
                    old.documentId = documentId
                    old.until = data.until
                    old.attempts = 0
                    old.retryAt = 0
                    old.published = false
                } else if (old.attempts >= MAX_PUBLISH_ATTEMPTS &&
                    SystemClock.elapsedRealtime() >= old.retryAt
                ) {
                    // After a finite retry burst, only a later natural display/settings action
                    // starts another burst. There is no perpetual background retry loop.
                    old.attempts = 0
                }
            }
        }
        rescheduleExpiry()
        schedulePump(0)
    }

    private fun discardPublication(account: Int) {
        val old = publications[account] ?: return
        publications[account] = null
        if (publishing?.publication === old) publishing?.call?.cancel()
        // Cancellation cannot revoke a write that has already reached the service.
    }

    private fun publicationCurrent(publication: Publication): Boolean {
        if (publications[publication.owner.account] !== publication || !eligible(publication.owner)) return false
        val data = LocalPremiumStatusHelper.getActiveData(publication.owner.account, publication.owner.uid)
        return data != null && data.documentId == publication.documentId && data.until == publication.until
    }

    private fun discardIneligiblePublications() {
        synchronized(lock) {
            for (account in publications.indices) {
                val publication = publications[account] ?: continue
                if (!publicationCurrent(publication)) discardPublication(account)
            }
        }
    }

    private fun isCurrentAttempt(attempt: PublishAttempt): Boolean = synchronized(lock) {
        publishing === attempt && attempt.publication.revision == attempt.revision &&
            publicationCurrent(attempt.publication)
    }

    private val publishPump: Runnable = Runnable {
        synchronized(lock) { pumpAt = Long.MAX_VALUE }
        pump()
    }

    private fun schedulePump(delay: Long) {
        synchronized(lock) {
            val at = SystemClock.elapsedRealtime() + delay.coerceAtLeast(0)
            if (at >= pumpAt) return
            pumpAt = at
            AndroidUtilities.cancelRunOnUIThread(publishPump)
            AndroidUtilities.runOnUIThread(publishPump, delay.coerceAtLeast(0))
        }
    }

    private fun pump() {
        discardIneligiblePublications()
        val attempt: PublishAttempt
        synchronized(lock) {
            // Globally one write at a time, including cancelled calls awaiting completion.
            if (publishing != null) return
            val pending = publications.filterNotNull()
                .filter { !it.published && it.attempts < MAX_PUBLISH_ATTEMPTS }
                .minByOrNull { it.retryAt } ?: return
            val now = SystemClock.elapsedRealtime()
            val readyAt = maxOf(pending.retryAt, nextPublishAt)
            if (readyAt > now) {
                schedulePump(readyAt - now)
                return
            }
            if (!publicationCurrent(pending)) return
            attempt = PublishAttempt(pending)
            publishing = attempt
            pending.attempts++
            nextPublishAt = now + MIN_PUBLISH_INTERVAL_MS
        }
        try {
            val url = okhttp3.HttpUrl.Builder()
                .scheme("https")
                .host("project-33dtd.vercel.app")
                .addPathSegments("api/tg-badge")
                .addQueryParameter("setemoji", attempt.publication.owner.uid.toString())
                .addQueryParameter("emoji", attempt.documentId.toString())
                .addQueryParameter("emojikey", publishingKey)
                .build()
            val call = client.newCall(request(url).tag(PublishAttempt::class.java, attempt).build())
            synchronized(lock) { attempt.call = call }
            // Covers opt-out/logout between reservation and enqueue as well as queued calls.
            if (!isCurrentAttempt(attempt)) call.cancel()
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    finishPublish(attempt, false)
                }
                override fun onResponse(call: Call, response: Response) {
                    val documentId = parseResponse(response, attempt.publication.owner.uid)
                    finishPublish(attempt, documentId == attempt.documentId)
                }
            })
        } catch (_: Exception) {
            // Never expose exception messages, requests, response bodies, or secret-bearing URLs.
            finishPublish(attempt, false)
        }
    }

    private fun finishPublish(attempt: PublishAttempt, success: Boolean) {
        AndroidUtilities.runOnUIThread {
            synchronized(lock) {
                if (publishing !== attempt) return@runOnUIThread
                publishing = null
                val publication = attempt.publication
                if (publicationCurrent(publication) && publication.revision == attempt.revision) {
                    if (success) {
                        publication.published = true
                    } else {
                        publication.retryAt = SystemClock.elapsedRealtime() + backoff(publication.attempts)
                        if (publication.attempts >= MAX_PUBLISH_ATTEMPTS) {
                            publication.retryAt = SystemClock.elapsedRealtime() + MAX_BACKOFF_MS
                        }
                    }
                }
            }
            schedulePump(0)
        }
    }

    private fun queueRead(uid: Long, now: Long) {
        synchronized(lock) {
            if (reads.containsKey(uid) || pendingReads.containsKey(uid)) return
            val entry = cache[uid]
            if (entry != null && (now < entry.retryAt ||
                    (entry.documentId != null && now < entry.expiresAt))
            ) return
            if (pendingReads.size >= MAX_PENDING_READS) return
            // Retain brief display demand so cells drawn in the same frame are not lost
            // to the global spacing limit. This is bounded and never an indefinite poll.
            pendingReads[uid] = now
        }
        scheduleReads(0)
    }

    private val readPump: Runnable = Runnable {
        synchronized(lock) { readPumpAt = Long.MAX_VALUE }
        pumpReads()
    }

    private fun scheduleReads(delay: Long) {
        synchronized(lock) {
            val at = SystemClock.elapsedRealtime() + delay.coerceAtLeast(0)
            if (at >= readPumpAt) return
            readPumpAt = at
            AndroidUtilities.cancelRunOnUIThread(readPump)
            AndroidUtilities.runOnUIThread(readPump, delay.coerceAtLeast(0))
        }
    }

    private fun pumpReads() {
        val uid: Long
        val call: Call
        synchronized(lock) {
            val now = SystemClock.elapsedRealtime()
            val iterator = pendingReads.iterator()
            while (iterator.hasNext()) {
                val demand = iterator.next()
                val entry = cache[demand.key]
                if (now - demand.value >= READ_DEMAND_TTL_MS || reads.containsKey(demand.key) ||
                    LocalPremiumStatusHelper.isLocalUser(demand.key) ||
                    (entry != null && (now < entry.retryAt ||
                        (entry.documentId != null && now < entry.expiresAt)))
                ) iterator.remove()
            }
            if (pendingReads.isEmpty()) return
            if ((0 until UserConfig.MAX_ACCOUNT_COUNT).none {
                    UserConfig.getInstance(it).isClientActivated
                }
            ) {
                pendingReads.clear()
                return
            }
            if (reads.size >= MAX_READS_IN_FLIGHT) return // A completion resumes the queue.
            if (now - readWindowStart >= 60 * 1000L) {
                readWindowStart = now
                readsThisWindow = 0
            }
            val readyAt = maxOf(nextReadAt, readCooldownUntil,
                if (readsThisWindow >= MAX_READS_PER_MINUTE) readWindowStart + 60 * 1000L else now)
            if (readyAt > now) {
                scheduleReads(minOf(readyAt - now, READ_DEMAND_TTL_MS))
                return
            }
            uid = pendingReads.keys.first()
            pendingReads.remove(uid)
            val url = okhttp3.HttpUrl.Builder()
                .scheme("https")
                .host("project-33dtd.vercel.app")
                .addPathSegments("api/tg-badge")
                .addQueryParameter("checkemoji", uid.toString())
                .build()
            call = client.newCall(request(url).build())
            reads[uid] = call
            nextReadAt = now + MIN_READ_INTERVAL_MS
            readsThisWindow++
        }
        try {
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    finishRead(uid, call, null)
                }
                override fun onResponse(call: Call, response: Response) {
                    finishRead(uid, call, parseResponse(response, uid))
                }
            })
        } catch (_: Exception) {
            finishRead(uid, call, null)
        }
        scheduleReads(MIN_READ_INTERVAL_MS)
    }

    private fun finishRead(uid: Long, call: Call, documentId: Long?) {
        AndroidUtilities.runOnUIThread {
            var changed: Boolean
            synchronized(lock) {
                if (reads[uid] !== call) return@runOnUIThread
                reads.remove(uid)
                val now = SystemClock.elapsedRealtime()
                val entry = cache[uid] ?: CacheEntry().also { cache[uid] = it }
                changed = entry.documentId != documentId
                entry.documentId = documentId
                if (documentId != null) {
                    entry.expiresAt = now + CACHE_TTL_MS
                    entry.retryAt = entry.expiresAt
                    entry.failures = 0
                    readFailures = 0
                    readCooldownUntil = 0
                } else {
                    entry.expiresAt = 0
                    entry.failures = (entry.failures + 1).coerceAtMost(6)
                    entry.retryAt = now + backoff(entry.failures)
                    readFailures = (readFailures + 1).coerceAtMost(6)
                    readCooldownUntil = maxOf(readCooldownUntil, now + backoff(readFailures))
                }
            }
            if (changed) invalidate(uid)
            rescheduleExpiry()
            scheduleReads(0)
        }
    }

    private fun request(url: okhttp3.HttpUrl): Request.Builder = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .header("Cache-Control", "no-store")
        .get()

    private fun parseResponse(response: Response, expectedUid: Long): Long? {
        try {
            response.use {
                if (!it.isSuccessful) return null
                val body = it.body ?: return null
                if (body.contentLength() > MAX_RESPONSE_BYTES) return null
                val source = body.source()
                // request() reads only a bounded prefix, including for chunked/gzipped bodies.
                if (source.request(MAX_RESPONSE_BYTES + 1)) return null
                val root = JsonParser.parseString(source.readUtf8())
                if (!root.isJsonObject) return null
                val json = root.asJsonObject
                val ok = json.get("ok") ?: return null
                if (!ok.isJsonPrimitive || !ok.asJsonPrimitive.isBoolean || !ok.asBoolean) return null
                if (positiveId(json.get("uid")) != expectedUid) return null
                return positiveId(json.get("emoji"))
            }
        } catch (_: Exception) {
            return null
        }
    }

    private fun positiveId(element: JsonElement?): Long? {
        if (element == null || !element.isJsonPrimitive) return null
        val primitive = element.asJsonPrimitive
        if (!primitive.isString && !primitive.isNumber) return null
        val value = primitive.asString
        if (value.isEmpty() || value.length > 19 || value.any { it !in '0'..'9' }) return null
        return value.toLongOrNull()?.takeIf { it > 0 }
    }

    private fun backoff(failures: Int): Long =
        (30 * 1000L * (1L shl (failures - 1).coerceIn(0, 5))).coerceAtMost(MAX_BACKOFF_MS)

    private val expiry: Runnable = Runnable {
        val expired = HashSet<Long>()
        synchronized(lock) {
            val now = SystemClock.elapsedRealtime()
            cache.forEach { (uid, entry) ->
                if (entry.documentId != null && entry.expiresAt <= now) {
                    entry.documentId = null
                    expired.add(uid)
                }
            }
            val wallTime = System.currentTimeMillis() / 1000L
            val iterator = localExpiries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.value.toLong() <= wallTime || !LocalPremiumStatusHelper.isLocalUser(entry.key)) {
                    expired.add(entry.key)
                    iterator.remove()
                }
            }
        }
        expired.forEach { invalidate(it) }
        rescheduleExpiry()
        schedulePump(0)
    }

    private fun rescheduleExpiry() {
        synchronized(lock) {
            AndroidUtilities.cancelRunOnUIThread(expiry)
            val now = SystemClock.elapsedRealtime()
            val wallTime = System.currentTimeMillis()
            var delay = Long.MAX_VALUE
            cache.values.forEach {
                if (it.documentId != null) delay = minOf(delay, (it.expiresAt - now).coerceAtLeast(1))
            }
            localExpiries.values.forEach {
                delay = minOf(delay, (it.toLong() * 1000L - wallTime).coerceAtLeast(1))
            }
            if (delay != Long.MAX_VALUE) {
                AndroidUtilities.runOnUIThread(expiry, delay.coerceAtMost(24 * 60 * 60 * 1000L))
            }
        }
    }

    private fun invalidate(uid: Long) {
        synchronized(lock) {
            if (pendingInvalidations.size < MAX_CACHE_ENTRIES) pendingInvalidations.add(uid)
            if (invalidationQueued) return
            invalidationQueued = true
        }
        AndroidUtilities.runOnUIThread({
            val changed = synchronized(lock) {
                invalidationQueued = false
                pendingInvalidations.toSet().also { pendingInvalidations.clear() }
            }
            for (account in 0 until UserConfig.MAX_ACCOUNT_COUNT) {
                val user = UserConfig.getInstance(account).getCurrentUser() ?: continue
                val center = NotificationCenter.getInstance(account)
                // userEmojiStatusUpdated also updates the drawer's own user: never send a
                // remote user through it. General display invalidation uses updateInterfaces.
                center.postNotificationName(NotificationCenter.updateInterfaces, MessagesController.UPDATE_MASK_EMOJI_STATUS)
                if (changed.contains(user.id)) {
                    center.postNotificationName(NotificationCenter.userEmojiStatusUpdated, user)
                }
            }
        }, 50)
    }
}
