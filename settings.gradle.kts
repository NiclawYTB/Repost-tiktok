pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "Repost-tiktok"
include(":app", ":overlay", ":url-validator", ":media-policy")
project(":url-validator").projectDir = file("modules/url-validator")
project(":media-policy").projectDir = file("modules/media-policy")
