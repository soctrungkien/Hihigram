package com.exteragram.messenger

import com.exteragram.messenger.export.ExportSettings
import com.exteragram.messenger.pillstack.custom.CustomPillIO
import org.telegram.messenger.AvatarCornerHelper
import org.telegram.messenger.MessageObject
import org.telegram.ui.ActionBar.BaseFragment
import java.io.File
import java.util.Locale

// Enums that used to be declared in ExteraConfig.kt. They must stay top-level so that
// `import com.exteragram.messenger.CameraType` (and the other two) keeps working.
enum class CameraType(val prefId: Int) {
    CAMERA_1(0),
    CAMERA_2(1),
    CAMERA_X(2)
}

enum class VideoMessagesCamera(val prefId: Int) {
    FRONT(0),
    REAR(1),
    ASK(2)
}

enum class IconPackType(val prefId: Int) {
    DEFAULT(0),
    SOLAR(1),
    REMIX(2)
}

enum class TabIconsMode(val prefId: Int) {
    ICONS_AND_TITLES(0),
    TITLES_ONLY(1),
    ICONS_ONLY(2)
}

const val PLACEHOLDERS = "exteraGramPlaceholders"

val pluginsEngine: Boolean
    get() = ExteraConfig.pluginsEngine

var pluginsSafeMode: Boolean
    get() = ExteraConfig.pluginsSafeMode
    set(value) {
        ExteraConfig.setPluginsSafeMode(value)
    }

val pluginsPySdkAutoUpdate: Boolean
    get() = ExteraConfig.pluginsPySdkAutoUpdate

val pluginsPySdkBetaVersions: Boolean
    get() = ExteraConfig.pluginsPySdkBetaVersions

val pluginsStaticAnalysis: Boolean
    get() = ExteraConfig.pluginsStaticAnalysis

fun loadConfig() = ExteraConfig.reloadConfig()

fun getSectionRadiusDp(): Int = ExteraConfig.getSectionRadiusDp()

@JvmOverloads
fun getAvatarCorners(size: Float, px: Boolean = false, forum: Boolean = false): Int =
    if (px) AvatarCornerHelper.getAvatarRoundRadiusPx(size, forum)
    else AvatarCornerHelper.getAvatarRoundRadius(size, forum)

var iconPack: IconPackType
    get() = IconPackType.values().getOrElse(ExteraConfig.getIconPack()) { IconPackType.DEFAULT }
    set(value) {
        ExteraConfig.setIconPack(value.prefId)
    }

var editingIconPackId: String?
    get() = ExteraConfig.getEditingIconPackId()
    set(value) {
        ExteraConfig.setEditingIconPackId(value)
    }

var exportTypes: Int
    get() = ExteraConfig.getExportTypes()
    set(value) {
        ExteraConfig.setExportTypes(value)
    }

var exportFullChats: Int
    get() = ExteraConfig.getExportFullChats()
    set(value) {
        ExteraConfig.setExportFullChats(value)
    }

var exportMediaTypes: Int
    get() = ExteraConfig.getExportMediaTypes()
    set(value) {
        ExteraConfig.setExportMediaTypes(value)
    }

var exportSizeLimit: Long
    get() = ExteraConfig.getExportSizeLimit()
    set(value) {
        ExteraConfig.setExportSizeLimit(value)
    }

var exportFormat: ExportSettings.Format
    get() = ExteraConfig.getExportFormat()
    set(value) {
        ExteraConfig.setExportFormat(value)
    }

var exportFolder: String
    get() = ExteraConfig.getExportFolder()
    set(value) {
        ExteraConfig.setExportFolder(value)
    }

/**
 * Compatibility facade for the top-level object from exteraGram. The full original
 * handler also dispatches to backup/plugin installs; those entry points are not
 * available in every flavor, so only the universally available ones are wired here.
 */
object ExteraFileHandler {
    @JvmStatic
    fun open(fragment: BaseFragment, file: File, fileName: String?, source: MessageObject?): Boolean {
        val name = fileName?.lowercase(Locale.ROOT) ?: return false
        val path = file.absolutePath
        return when {
            name.endsWith(".icons") -> {
                // Icon packs are not part of this port; IconManager only exposes the
                // notification icon helpers. Accept the file without installing it.
                true
            }
            CustomPillIO.isPillFile(name) -> {
                CustomPillIO.handleFile(fragment, path)
                true
            }
            else -> false
        }
    }
}
