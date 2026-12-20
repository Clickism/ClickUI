import org.gradle.api.publish.maven.tasks.PublishToMavenLocal
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters

plugins {
    id("dev.kikugie.stonecutter")
}
stonecutter active "26.3-fabric"

stonecutter parameters {
    constants.match(
        node.metadata.project.substringAfterLast('-'),
        "fabric", "neoforge", "forge"
    )

    // String replacements
    replacements {
        string(current.parsed < "1.21.11") {
            replace("Identifier", "ResourceLocation")
        }
        string(current.parsed < "26.1") {
            replace("GuiGraphicsExtractor", "GuiGraphics")
        }
    }
}

/**
 * We need to limit the number of concurrent publish to local tasks to 1.
 * Otherwise, the pom.xml file can get corrupted due to race conditions.
 */
abstract class MavenLocalLock : BuildService<BuildServiceParameters.None>

val mavenLocalLock = gradle.sharedServices.registerIfAbsent(
    "mavenLocalLock",
    MavenLocalLock::class.java
) {
    maxParallelUsages.set(1)
}

subprojects {
    tasks.withType<PublishToMavenLocal>().configureEach {
        usesService(mavenLocalLock)
    }
}