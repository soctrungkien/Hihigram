/**
 * Minimal stub of CherrygramFirebaseConfig for Hihigram compile.
 * Only the Deleted Gifts knobs used by DeletedGiftsManager are provided.
 */
package uz.unnarsx.cherrygram.core.configs

import android.app.Activity
import android.content.SharedPreferences
import androidx.annotation.Keep
import org.telegram.messenger.ApplicationLoader

@Keep
object CherrygramFirebaseConfig {

    private val sharedPreferences: SharedPreferences =
        ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Activity.MODE_PRIVATE)

    var showDeletedGifts: Boolean
        get() = sharedPreferences.getBoolean("CG_ShowDeletedGifts", false)
        set(value) = sharedPreferences.edit().putBoolean("CG_ShowDeletedGifts", value).apply()

    var deletedGiftsConfigURL: String
        get() = sharedPreferences.getString(
            "CG_DeletedGiftsConfigURL",
            "https://gitlab.com/arsLan4k1390/Cherrygram-IDS/-/raw/main/gift_list.json?inline=false"
        ) ?: "https://gitlab.com/arsLan4k1390/Cherrygram-IDS/-/raw/main/gift_list.json?inline=false"
        set(value) = sharedPreferences.edit().putString("CG_DeletedGiftsConfigURL", value).apply()

    var deletedGiftsStickerPackName: String
        get() = sharedPreferences.getString("CG_DeletedGiftsStickerPackLink", "Cherrygram_HiddenGifts")
            ?: "Cherrygram_HiddenGifts"
        set(value) = sharedPreferences.edit().putString("CG_DeletedGiftsStickerPackLink", value).apply()

    var deletedGiftsStickerPackOffset: Int
        get() = sharedPreferences.getInt("CG_DeletedGiftsStickerpackOffset", 0)
        set(value) = sharedPreferences.edit().putInt("CG_DeletedGiftsStickerpackOffset", value).apply()
}
