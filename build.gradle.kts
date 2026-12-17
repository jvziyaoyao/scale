import scale.versionName

plugins {
    id("org.jetbrains.dokka")
}

tasks.dokkaHtmlMultiModule {
    moduleName.set("Scale")
    moduleVersion.set(project.versionName)
    outputDirectory.set(file("$rootDir/doc/docs/reference"))
}

// 过滤掉发布到 Maven Central 时 Gradle 生成的多余校验文件（.asc.*、.sha256、.sha512），
// 仅保留 Maven Central 实际使用的主文件、.asc、.md5 和 .sha1。
// NOTE: 当前 Gradle 8.11.1 + vanniktech maven-publish 0.32.0 下的临时方案；
// 后续若升级至 Gradle 9.0+ 且同步升级 vanniktech maven-publish >= 0.37.0，
// 插件已默认排除 .asc.* 及 sha256/sha512（可通过 mavenCentralChecksums /
// mavenCentralExcludeSignatureChecksums 配置），届时应移除此处 doLast 过滤逻辑，
// 同时也避免 Gradle 9 下 configuration cache / subprojects task 钩子的兼容问题。
subprojects {
    tasks.withType<PublishToMavenRepository>().configureEach {
        if (name.endsWith("ToMavenCentralRepository")) {
            doLast {
                val repoUri = repository?.url ?: return@doLast
                if (!repoUri.scheme.equals("file", ignoreCase = true)) return@doLast
                val stagingDir = file(repoUri)
                if (!stagingDir.isDirectory) return@doLast
                stagingDir.walkTopDown()
                    .filter { it.isFile }
                    .forEach { file ->
                        val fileName = file.name
                        val isSignatureChecksum = fileName.endsWith(".asc.md5") ||
                            fileName.endsWith(".asc.sha1") ||
                            fileName.endsWith(".asc.sha256") ||
                            fileName.endsWith(".asc.sha512")
                        val isUnusedChecksum = fileName.endsWith(".sha256") ||
                            fileName.endsWith(".sha512")
                        if (isSignatureChecksum || isUnusedChecksum) {
                            file.delete()
                        }
                    }
            }
        }
    }
}