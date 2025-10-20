import java.util.*

plugins {
    id("fabric-loom") version "1.11-SNAPSHOT"
    id("io.freefair.lombok") version "8.14"
}

val versionsDir = rootProject.file("versions")
val versions = versionsDir.list().map { name -> name.replace(".properties", "") }
println("all version => $versions")
// 获取当前构建的版本（从命令行参数或默认值）
val currentMcVersion =
    project.findProperty("minecraft_version")?.toString() ?: properties["minecraft_version"].toString()

println("load properties to => ${currentMcVersion}.properties")
val prop = Properties().apply {
    val file = rootProject.file("versions/${currentMcVersion}.properties")
    if (file.exists()) {
        load(file.inputStream())
    }
}

base {
    archivesName = "${properties["archives_base_name"] as String}-$currentMcVersion"
    version = properties["mod_version"] as String
    group = properties["maven_group"] as String
}

repositories {
    maven {
        name = "meteor-maven"
        url = uri("https://maven.meteordev.org/releases")
    }
    maven {
        name = "meteor-maven-snapshots"
        url = uri("https://maven.meteordev.org/snapshots")
    }
}

// Configuration that holds jars to include in the jar
val extraLibs: Configuration by configurations.creating

dependencies {
    // Fabric
    minecraft("com.mojang:minecraft:${currentMcVersion}")
    mappings("net.fabricmc:yarn:${prop.getProperty("yarn_mappings")}:v2")
    modImplementation("net.fabricmc:fabric-loader:${prop.getProperty("loader_version")}")

    // 使用配置中定义的meteor版本
    modImplementation("meteordevelopment:meteor-client:${prop.getProperty("meteor_version")}")

    configurations.implementation.get().extendsFrom(extraLibs)
}

// 为每个版本创建构建任务
versions.forEach { versionName ->
    val taskName = "buildFor${versionName.replace(".", "")}"

    tasks.register(taskName, Exec::class) {
        group = "build"
        description = "Build jar for Minecraft $versionName"

        workingDir = projectDir

        // 根据操作系统选择命令
        if (System.getProperty("os.name").lowercase().contains("windows")) {
            commandLine(
                "cmd",
                "/c",
                "gradlew.bat",
                "clean",
                "build",
                "-x",
                "test",
                "--no-configuration-cache",
                "-Pminecraft_version=$versionName"
            )
        } else {
            commandLine(
                "./gradlew",
                "clean",
                "build",
                "-x",
                "test",
                "--no-configuration-cache",
                "-Pminecraft_version=$versionName"
            )
        }

        // 构建完成后复制jar文件到版本特定的目录
        doLast {
            val buildLibsDir = file("build/libs")
            val versionDir = file("build/versions/$versionName")
            versionDir.mkdirs()

            buildLibsDir.listFiles()?.forEach { jarFile ->
                if (jarFile.name.endsWith(".jar") && !jarFile.name.contains("sources")) {
                    val targetFile = File(versionDir, jarFile.name)
                    jarFile.copyTo(targetFile, overwrite = true)
                    println("Copied ${jarFile.name} to ${targetFile.absolutePath}")
                }
            }
        }
    }
}

// 创建构建所有版本的任务
tasks.register("buildAll") {
    group = "build"
    description = "Build jars for all Minecraft versions"

    dependsOn(versions.map { "buildFor${it.replace(".", "")}" })
}

tasks.withType<Jar> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

sourceSets {
    main {
        java {
            val currentVersion = currentMcVersion.replace(".", "").toInt()
            val implDir = File(sourceSets.main.get().java.srcDirs.first(), properties["multi_impl"] as String)
            println("all implDirs => ${implDir.list().contentToString()}")
            val verMap = mutableMapOf<String, MutableList<Int>>()
            val verFileMap = mutableMapOf<String, String>()
            for (vPath in implDir.listFiles()) {
                if (vPath.exists() && vPath.isDirectory) {
                    val versionNumber = vPath.name.replace("v", "").toInt()
                    vPath.walkTopDown().forEach { javaFile ->
                        if (javaFile.isFile && javaFile.extension == "java") {
                            var vs = verMap[javaFile.name]
                            if (vs == null) {
                                vs = mutableListOf()
                                verMap[javaFile.name] = vs
                            }
                            vs.add(versionNumber)
                            verFileMap[javaFile.name + versionNumber] = javaFile.path
                        }
                    }
                }
            }

            // 选择最佳版本，其他版本排除
            verMap.forEach { (name, vs) ->
                var useVer: Int = -1
                vs.sortByDescending { it -> it }
                vs.forEach { ver ->
                    if (useVer == -1 && ver <= currentVersion) {
                        useVer = ver
                    } else {
                        var fullJavaPath = verFileMap[name + ver]
                        fullJavaPath = fullJavaPath?.substring(fullJavaPath.indexOf("\\src\\main\\java\\") + 15, fullJavaPath.length)
                        fullJavaPath = fullJavaPath?.replace("\\", "/")
                        exclude(fullJavaPath)
                        println("exclude => $fullJavaPath")
                    }
                }
            }
        }
    }
}



tasks {
    processResources {

        val propertyMap = mapOf(
            "version" to version,
            "mc_version" to prop.getProperty("minecraft_dependency"),
        )

        inputs.properties(propertyMap)

        filteringCharset = "UTF-8"

        filesMatching("fabric.mod.json") {
            expand(propertyMap)
        }
    }

    jar {
        val archiveName = base.archivesName.get()
        from("LICENSE") {
            rename { "${it}_$archiveName" }
        }
        from({
            extraLibs.map { if (it.isDirectory) it else zipTree(it) }
        })
    }

    java {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    withType<JavaCompile> {
        options.encoding = "UTF-8"
        options.release = 21

    }
}
