package org.telegram.plugin

import com.android.build.api.variant.AndroidComponentsExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register
import org.telegram.tasks.localization.GenerateLocalizationUtilsJavaTask

class TelegramBuildPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        val androidComponents =
            project.extensions.findByType(AndroidComponentsExtension::class.java)
                ?: error("Apply com.android.application/library before org.telegram.build-plugin")

        androidComponents.onVariants { variant ->
            val suffix = variant.name.replaceFirstChar { it.uppercase() }

            val task = project.tasks.register<GenerateLocalizationUtilsJavaTask>(
                "generate${suffix}LocalizationUtilsJava"
            ) {
                localizationFiles.from(
                    project.fileTree("src/main/res") {
                        include("values-*/strings.xml", "values-*/strings_na.xml", "values-*/strings_nax.xml", "values-*/strings_naxf.xml", "values-*/strings_neko.xml", "values-*/strings_badge.xml", "values-*/strings_export.xml", "values-*/strings_port_extra.xml", "values-*/strings_port_light.xml", "values-*/hihigram_light_updates.xml", "values-*/hihigram_login.xml", "values-*/hihigram_topics.xml", "values-*/strings_cherrygram.xml", "values-*/extera_port_strings.xml", "values-*/extera_plugin_port_strings.xml", "values-*/hihigram_extras.xml", "values-*/hihigram_transfer.xml", "values-*/hihigram_utilities.xml", "values-*/hihigram_settings.xml", "values-*/hihigram_autoread.xml", "values-*/hihigram_notifications.xml", "values-*/strings_hihigram_status.xml", "values-*/strings_hihigram_ocr.xml", "values-*/strings_hihigram_stars.xml")
                    }
                )

                javaOutputDir.set(
                    project.layout.buildDirectory.dir(
                        "generated/generateLocalizationUtilsJava/${variant.name}"
                    )
                )
            }

            variant.sources.java?.addGeneratedSourceDirectory(
                task,
                GenerateLocalizationUtilsJavaTask::javaOutputDir
            )
        }
    }
}