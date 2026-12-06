package org.telegram.plugin

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.ApplicationVariant
import com.android.build.gradle.internal.res.LinkApplicationAndroidResourcesTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register
import org.telegram.tasks.GenerateStringResourceIdsAssetTask
import org.telegram.tasks.GenerateLottieMetadataAssetFileTask
import org.telegram.tasks.TelegramStringsTask

class TelegramBuildAppPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val telegramModule = project.project(":TMessagesProj")
        val androidComponents =
            project.extensions.findByType(AndroidComponentsExtension::class.java)
                ?: error("Apply com.android.application/library before org.telegram.build-app-plugin")

        androidComponents.onVariants { variant ->
            val suffix = variant.name.replaceFirstChar { it.uppercase() }

            val task = project.tasks.register<TelegramStringsTask>(
                "generate${suffix}TelegramStrings"
            ) {
                stringsXml.from(
                    telegramModule.fileTree("src/main/res/values") {
                        include("strings.xml", "strings_na.xml", "strings_nax.xml", "strings_naxf.xml", "strings_neko.xml", "strings_badge.xml", "strings_export.xml", "strings_port_extra.xml", "strings_port_light.xml", "hihigram_light_updates.xml", "hihigram_login.xml", "hihigram_topics.xml", "strings_cherrygram.xml", "extera_port_strings.xml", "extera_plugin_port_strings.xml", "hihigram_extras.xml", "hihigram_transfer.xml", "hihigram_utilities.xml", "hihigram_settings.xml", "hihigram_autoread.xml", "hihigram_notifications.xml", "strings_hihigram_status.xml", "strings_hihigram_ocr.xml", "strings_hihigram_stars.xml")
                    },
                    project.fileTree("src/main/res/values") {
                        include("strings.xml", "strings_na.xml", "strings_nax.xml", "strings_naxf.xml", "strings_neko.xml", "strings_badge.xml", "strings_export.xml", "strings_port_extra.xml", "strings_port_light.xml", "hihigram_light_updates.xml", "hihigram_login.xml", "hihigram_topics.xml", "strings_cherrygram.xml", "extera_port_strings.xml", "extera_plugin_port_strings.xml", "hihigram_extras.xml", "hihigram_transfer.xml", "hihigram_utilities.xml", "hihigram_settings.xml", "hihigram_autoread.xml", "hihigram_notifications.xml", "strings_hihigram_status.xml", "strings_hihigram_ocr.xml", "strings_hihigram_stars.xml")
                    }
                )

                localizationFiles.from(
                    telegramModule.fileTree("src/main/res") {
                        include("values-*/strings.xml", "values-*/strings_na.xml", "values-*/strings_nax.xml", "values-*/strings_naxf.xml", "values-*/strings_neko.xml", "values-*/strings_badge.xml", "values-*/strings_export.xml", "values-*/strings_port_extra.xml", "values-*/strings_port_light.xml", "values-*/hihigram_light_updates.xml", "values-*/hihigram_login.xml", "values-*/hihigram_topics.xml", "values-*/strings_cherrygram.xml", "values-*/extera_port_strings.xml", "values-*/extera_plugin_port_strings.xml", "values-*/hihigram_extras.xml", "values-*/hihigram_transfer.xml", "values-*/hihigram_utilities.xml", "values-*/hihigram_settings.xml", "values-*/hihigram_autoread.xml", "values-*/hihigram_notifications.xml", "values-*/strings_hihigram_status.xml", "values-*/strings_hihigram_ocr.xml", "values-*/strings_hihigram_stars.xml")
                    },
                    project.fileTree("src/main/res") {
                        include("values-*/strings.xml", "values-*/strings_na.xml", "values-*/strings_nax.xml", "values-*/strings_naxf.xml", "values-*/strings_neko.xml", "values-*/strings_badge.xml", "values-*/strings_export.xml", "values-*/strings_port_extra.xml", "values-*/strings_port_light.xml", "values-*/hihigram_light_updates.xml", "values-*/hihigram_login.xml", "values-*/hihigram_topics.xml", "values-*/strings_cherrygram.xml", "values-*/extera_port_strings.xml", "values-*/extera_plugin_port_strings.xml", "values-*/hihigram_extras.xml", "values-*/hihigram_transfer.xml", "values-*/hihigram_utilities.xml", "values-*/hihigram_settings.xml", "values-*/hihigram_autoread.xml", "values-*/hihigram_notifications.xml", "values-*/strings_hihigram_status.xml", "values-*/strings_hihigram_ocr.xml", "values-*/strings_hihigram_stars.xml")
                    }
                )

                stringsOutputDir.set(
                    project.layout.buildDirectory.dir(
                        "generated/telegramStrings/${variant.name}/res"
                    )
                )

                assetsOutputDir.set(
                    project.layout.buildDirectory.dir(
                        "generated/telegramStrings/${variant.name}/assets"
                    )
                )

                stableIdsFile.set(
                    project.layout.buildDirectory.file(
                        "generated/telegramStrings/${variant.name}/stable-ids.txt"
                    )
                )

                resourcePackageName.set((variant as ApplicationVariant).applicationId)
            }

            variant.sources.res?.addGeneratedSourceDirectory(
                task,
                TelegramStringsTask::stringsOutputDir
            )

            variant.sources.assets?.addGeneratedSourceDirectory(
                task,
                TelegramStringsTask::assetsOutputDir
            )

            (variant as ApplicationVariant).androidResources.aaptAdditionalParameters.addAll(
                task.flatMap { telegramStringsTask ->
                    telegramStringsTask.stableIdsFile.map { stableIdsFile ->
                        listOf(
                            "--stable-ids",
                            stableIdsFile.asFile.absolutePath
                        )
                    }
                }
            )

            project.tasks.withType(LinkApplicationAndroidResourcesTask::class.java).configureEach {
                if (name == "process${suffix}Resources") {
                    dependsOn(task)

                    doFirst {
                        println("=== $path ===")
                        println("AAPT additional parameters:")
                        aaptAdditionalParameters.get().forEach {
                            println("  $it")
                        }
                    }
                }
            }
        }

        androidComponents.onVariants { variant ->
            val suffix = variant.name.replaceFirstChar { it.uppercase() }
            val task = project.tasks.register<GenerateStringResourceIdsAssetTask>("generate${suffix}StringResourceIdsAsset") {
                runtimeSymbolList.set(variant.artifacts.get(SingleArtifact.RUNTIME_SYMBOL_LIST))
                outputDir.set(project.layout.buildDirectory.dir("generated/stringResourceIds/${variant.name}/assets"))
            }
            variant.sources.assets?.addGeneratedSourceDirectory(task, GenerateStringResourceIdsAssetTask::outputDir)
        }

        androidComponents.onVariants { variant ->
            val suffix = variant.name.replaceFirstChar { it.uppercase() }
            val lottieTask = project.tasks.register<GenerateLottieMetadataAssetFileTask>("generate${suffix}LottieMeta") {
                runtimeSymbolList.set(variant.artifacts.get(SingleArtifact.RUNTIME_SYMBOL_LIST))
                variant.sources.res?.all?.let { layers ->
                    rawResourceDirs.from(
                        telegramModule.fileTree("src/main/res") {
                            include("raw*/*.json")
                        },
                        project.fileTree("src/main/res") {
                            include("raw*/*.json")
                        }
                    )
                }
            }

            variant.sources.assets?.addGeneratedSourceDirectory(lottieTask, GenerateLottieMetadataAssetFileTask::outputDir)
        }
    }
}
