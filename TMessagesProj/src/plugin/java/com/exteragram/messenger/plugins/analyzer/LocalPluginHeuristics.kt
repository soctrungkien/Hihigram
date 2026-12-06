/*
 * Local, non-executing fallback for the exteraGram analyzer integration.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.exteragram.messenger.plugins.analyzer

import com.exteragram.messenger.plugins.PluginStrings
import org.telegram.messenger.R
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Text indicators, not a Python interpreter, permission sandbox, or malware verdict. */
internal object LocalPluginHeuristics {
    const val VERSION = "local-heuristic-v1"
    private const val MAX_BYTES = 2 * 1024 * 1024

    private class Rule(val id: String, val severity: Int, val title: Int, pattern: String) {
        val regex = Regex(pattern, setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
    }

    private val rules = listOf(
        Rule("local.app.hooks", 1, R.string.HihigramPluginIndicatorHooks, "\\b(?:hook_method|hook_all_methods|find_and_hook_method|add_hook|XposedBridge|MethodHook|add_on_ui_thread_hook)\\b"),
        Rule("local.app.ui", 0, R.string.HihigramPluginIndicatorUi, "\\b(?:create_settings|add_menu_item|BulletinFactory|show_dialog|BaseFragment|run_on_ui_thread)\\b"),
        Rule("local.code.dynamic", 2, R.string.HihigramPluginIndicatorDynamic, "\\b(?:exec|eval|compile|__import__)\\s*\\(|\\b(?:importlib|DexClassLoader|InMemoryDexClassLoader|loadDex)\\b"),
        Rule("local.code.process", 2, R.string.HihigramPluginIndicatorProcess, "\\b(?:subprocess|ProcessBuilder|Runtime\\.getRuntime|os\\.system|os\\.popen)\\b"),
        Rule("local.messages.access", 1, R.string.HihigramPluginIndicatorMessages, "\\b(?:MessageObject|MessagesController|MessagesStorage|SendMessagesHelper|send_message|delete_messages|on_new_message|TL_messages_\\w+)\\b"),
        Rule("local.network.access", 1, R.string.HihigramPluginIndicatorNetwork, "\\b(?:requests|urllib|httpx|aiohttp|socket|OkHttpClient|HttpURLConnection|sendRequest)\\b|https?://"),
        Rule("local.files.access", 1, R.string.HihigramPluginIndicatorFiles, "\\b(?:open|FileInputStream|FileOutputStream)\\s*\\(|\\b(?:pathlib|shutil|os\\.remove|os\\.unlink|java\\.io|read_bytes|write_bytes|read_text|write_text)\\b"),
        Rule("local.device.access", 1, R.string.HihigramPluginIndicatorDevice, "\\b(?:ClipboardManager|LocationManager|TelephonyManager|ANDROID_ID|Settings\\.Secure|android\\.permission|CameraManager|AudioRecord|getSystemService)\\b"),
        Rule("local.account.access", 2, R.string.HihigramPluginIndicatorAccount, "\\b(?:auth_key|authKey|session_file|session_string|StringSession|TL_auth_\\w+|TL_account_\\w+)\\b"),
        Rule("local.stealth.encoded", 1, R.string.HihigramPluginIndicatorEncoded, "\\b(?:b64decode|b85decode|a85decode|base64|marshal|zlib|ctypes|loadLibrary)\\b"),
        Rule("local.packages.external", 1, R.string.HihigramPluginIndicatorPackages, "^[\\t ]*__requirements__[\\t ]*=|\\b(?:pip\\.main|pip_install|install_package)\\b"),
    )

    fun analyze(file: File): AnalyzerReport? {
        if (!file.isFile || file.length() == 0L || file.length() > MAX_BYTES) return null
        // Archives and bytecode are not Python source, even if their bytes happen to decode.
        if (file.extension.lowercase(java.util.Locale.ROOT) !in setOf("py", "plugin")) return null
        // Bounded even if another writer grows the file during the read.
        val bytes = file.inputStream().use { input ->
            val data = input.readNBytesCompat(MAX_BYTES + 1)
            if (data.size > MAX_BYTES) return null
            data
        }
        if (bytes.isEmpty() || bytes.any { it == 0.toByte() }) return null
        // Reject common binary/container signatures even if renamed as a source file.
        if (bytes.size >= 4 && ((bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte())
                || (bytes[0] == 0x7f.toByte() && bytes[1] == 0x45.toByte()
                    && bytes[2] == 0x4c.toByte() && bytes[3] == 0x46.toByte()))) return null
        if (bytes.any { byte -> (byte.toInt() and 0xff).let { it < 0x20 && it != 9 && it != 10 && it != 12 && it != 13 } }) return null
        val text = runCatching {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
                .replace("\r\n", "\n").replace('\r', '\n')
        }.getOrNull() ?: return null
        if (text.isBlank()) return null
        val findings = LinkedHashMap<String, AnalyzerReport.Finding>()
        val statements = ArrayList<AnalyzerReport.Statement>()
        for (rule in rules) {
            val matches = rule.regex.findAll(text).take(3).toList()
            if (matches.isEmpty()) continue
            val title = PluginStrings.get(rule.title)
            var line = 1
            var cursor = 0
            val evidence = matches.map { match ->
                while (cursor < match.range.first) {
                    if (text[cursor++] == '\n') line++
                }
                AnalyzerReport.Evidence("0", line, null, null, null, emptyList(), "", line, null)
            }
            findings[rule.id] = AnalyzerReport.Finding(rule.id, rule.severity, title, emptyList(), listOf(rule.id), evidence, evidence.size)
            statements.add(AnalyzerReport.Statement(rule.id, rule.severity, title, emptyList(), listOf(rule.id), listOf(rule.id)))
        }
        // This is only a co-occurrence warning. It does not establish a data/control flow.
        if (findings.containsKey("local.network.access") && findings.containsKey("local.code.dynamic")) {
            statements.add(AnalyzerReport.Statement("local.code.remote", 3,
                PluginStrings.get(R.string.HihigramPluginIndicatorRemote), emptyList(),
                listOf("local.network.access", "local.code.dynamic"), emptyList()))
        }
        return AnalyzerReport(VERSION, statements.maxOfOrNull { it.severity } ?: AnalyzerReport.SEVERITY_NONE,
            statements.sortedByDescending { it.severity }, findings, listOf("local_heuristic"),
            mapOf("0" to AnalyzerReport.Artifact(file.name, "python")), 0)
    }

    fun title(id: String): String? = when (id) {
        "local.code.remote" -> PluginStrings.get(R.string.HihigramPluginIndicatorRemote)
        else -> rules.firstOrNull { it.id == id }?.let { PluginStrings.get(it.title) }
    }

    fun description(id: String): String? {
        val resource = when (id) {
            "local.app.hooks" -> R.string.HihigramPluginIndicatorHooksInfo
            "local.app.ui" -> R.string.HihigramPluginIndicatorUiInfo
            "local.code.dynamic" -> R.string.HihigramPluginIndicatorDynamicInfo
            "local.code.process" -> R.string.HihigramPluginIndicatorProcessInfo
            "local.messages.access" -> R.string.HihigramPluginIndicatorMessagesInfo
            "local.network.access" -> R.string.HihigramPluginIndicatorNetworkInfo
            "local.files.access" -> R.string.HihigramPluginIndicatorFilesInfo
            "local.device.access" -> R.string.HihigramPluginIndicatorDeviceInfo
            "local.account.access" -> R.string.HihigramPluginIndicatorAccountInfo
            "local.stealth.encoded" -> R.string.HihigramPluginIndicatorEncodedInfo
            "local.packages.external" -> R.string.HihigramPluginIndicatorPackagesInfo
            "local.code.remote" -> R.string.HihigramPluginIndicatorRemoteInfo
            else -> return null
        }
        return PluginStrings.get(resource)
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val result = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (result.size() < limit) {
            val count = read(buffer, 0, minOf(buffer.size, limit - result.size()))
            if (count < 0) break
            result.write(buffer, 0, count)
        }
        return result.toByteArray()
    }
}
