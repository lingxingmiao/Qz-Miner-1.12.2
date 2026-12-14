import org.jetbrains.gradle.ext.Gradle
import org.jetbrains.gradle.ext.compiler
import org.jetbrains.gradle.ext.runConfigurations
import org.jetbrains.gradle.ext.settings
import java.util.zip.ZipFile

plugins {
    id("java")
    id("java-library")
    id("maven-publish")
    id("org.jetbrains.gradle.plugin.idea-ext") version "1.1.7"
    id("eclipse")
    // 1.4.9 鏄湰鏈哄彲鐢ㄧ殑 RFG锛?.x 闇€瑕?JDK 25 鎵嶈兘鍔犺浇鎻掍欢绫汇€?
    id("com.gtnewhorizons.retrofuturagradle") version "1.4.9"
    id("com.palantir.git-version") version "3.1.0"
}

@Suppress("PropertyName")
val mod_version: String by project
@Suppress("PropertyName")
val maven_group: String by project
@Suppress("PropertyName")
val mod_id: String by project
@Suppress("PropertyName")
val archives_base_name: String by project
@Suppress("PropertyName")
val uilib_version: String by project
@Suppress("PropertyName")
val use_mixins: String by project
@Suppress("PropertyName")
val use_access_transformer: String by project
@Suppress("PropertyName")
val use_assetmover: String by project

group = maven_group
version = mod_version

java {
    toolchain {
        // 妯＄粍瀛楄妭鐮佸浐瀹?Java 8锛涘涓?Forge 1.12.2 杩愯鍦?Java 8銆?
        languageVersion.set(JavaLanguageVersion.of(8))
        vendor.set(JvmVendorSpec.AZUL)
    }
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    // 璺ㄧ増鏈Щ妞嶆湡閿欒閲忓ぇ锛岄粯璁?100 鏉′笂闄愪細鎶婃竻鍗曟埅鏂紱淇濈暀瀹屾暣璇婃柇渚夸簬閫愭潯鏀舵暃銆?
    options.compilerArgs.addAll(listOf("-Xmaxerrs", "5000", "-Xdiags:verbose"))
}

minecraft {
    mcVersion.set("1.12.2")

    // MCP 鏄犲皠涓?1.7.10 鍩虹嚎涓€鑷寸殑 stable 閫氶亾锛屼絾鐗堟湰鍙峰彇 1.12.2 鐨?39銆?
    mcpMappingChannel.set("stable")
    mcpMappingVersion.set("39")

    username.set("Quanhu_Heiqi")

    val args = mutableListOf("-ea:${maven_group}")
    if (use_mixins.toBoolean()) {
        args += "-Dmixin.hotSwap=true"
        args += "-Dmixin.checks.interfaces=true"
        args += "-Dmixin.debug.export=true"
    }
    extraRunJvmArguments.addAll(args)

    useDependencyAccessTransformers.set(true)

    // 鐢熸垚 club.heiqi.qz_miner.Tags锛屼繚鎸佷笌 1.7.10 鍩虹嚎鐩稿悓鐨勭被鍚嶄笌瀛楁鍚嶃€?
    injectedTags.put("VERSION", project.version)
    injectedTags.put("MOD_ID", mod_id)
    injectedTags.put("MOD_NAME", "Qz Miner")
}

tasks.injectTags.configure {
    outputClassName.set("${maven_group}.Tags")
}

repositories {
    maven {
        name = "CleanroomMC Maven"
        url = uri("https://maven.cleanroommc.com")
    }
    maven {
        name = "SpongePowered Maven"
        url = uri("https://repo.spongepowered.org/repository/maven-public/")
    }
    maven {
        name = "GTNH Maven"
        url = uri("https://nexus.gtnewhorizons.com/repository/public/")
    }
    maven {
        name = "CurseMaven"
        url = uri("https://cursemaven.com")
        content {
            includeGroup("curse.maven")
        }
    }
    mavenCentral()
    mavenLocal() // UILib 1.12.2 development 鍒跺搧鏈湴瀹夎浣嶇疆锛屽繀椤婚潬鍚?
}

dependencies {
    // Qz-UILib 5.0锛欳ore 鎻愪緵閰嶇疆/Scene 妗嗘灦锛宮inecraft-host 鎻愪緵 1.12.2 瀹夸富銆?
    // 涓?1.7.10 鍩虹嚎鍚岀増锛屽涓讳粠 Maven 瑙ｆ瀽鑰屼笉鍐呭祵銆?
    val uilibRepositoryProvided = project.hasProperty("uilibRepository")
    if (uilibRepositoryProvided) {
        repositories.maven {
            url = uri(project.property("uilibRepository").toString())
        }
    }
    implementation("asia.quanhuzeyu.uilib:core:${uilib_version}:java8") { isTransitive = false }
    runtimeOnly("asia.quanhuzeyu.uilib:font-adapter:${uilib_version}:java8") { isTransitive = false }

    if (use_mixins.toBoolean()) {
        // MixinBooter 12.5 鍐呯疆 MixinExtras 0.5.x锛屾弧瓒冲熀绾胯姹傜殑 @ModifyExpressionValue銆?
        implementation("zone.rong:mixinbooter:12.5")
        val mixin = modUtils.enableMixins(
            "org.spongepowered:mixin:0.8.5",
            "mixins.${archives_base_name}.refmap.json"
        ) as String
        annotationProcessor(mixin) { isTransitive = false }
        annotationProcessor("org.ow2.asm:asm-debug-all:5.2")
        annotationProcessor("com.google.guava:guava:24.1.1-jre")
        annotationProcessor("com.google.code.gson:gson:2.8.6")
    }

    testImplementation("junit:junit:4.13.2")
}

@Suppress("Deprecation")
if (use_access_transformer.toBoolean()) {
    for (at in sourceSets.getByName("main").resources.files) {
        if (at.name.toLowerCase().endsWith("_at.cfg")) {
            tasks.deobfuscateMergedJarToSrg.get().accessTransformerFiles.from(at)
            tasks.srgifyBinpatchedJar.get().accessTransformerFiles.from(at)
        }
    }
}

@Suppress("UnstableApiUsage")
tasks.withType<ProcessResources> {
    // mcVersion 鏄?Property<String>锛氬繀椤?.get() 鍙栧€硷紝鍚﹀垯 expand 浼氭妸灞炴€ц〃杈惧紡
    // 鍘熸枃鍐欒繘 mcmod.info锛?extension 'minecraft' property 'mcVersion'"锛夛紝
    // 浣?mcversion 闈炴硶锛孎ML 浼氬垽瀹氬厓鏁版嵁鏃犳晥骞惰烦杩囨暣涓?mod銆?
    val mcVersionValue = minecraft.mcVersion.get()
    inputs.property("version", project.version)
    inputs.property("mcversion", mcVersionValue)

    filesMatching(arrayListOf("mcmod.info", "pack.mcmeta")) {
        expand(
            "version" to project.version,
            "mcversion" to mcVersionValue
        )
    }

    if (use_access_transformer.toBoolean()) {
        rename("(.+_at.cfg)", "META-INF/$1")
    }
}

/*
 * UILib 的字体引擎（IsolatedFontEngine）通过自身 classloader 读取
 * assets/qz_uilib/runtime/font/index.txt 与其列出的 LWJGL3 字体绑定 jar。
 * 这些资源在上游 font-adapter 制品里；为避免依赖「跨 mod jar 的 classloader 可见性」，
 * 构建时把它们解压进本模组 jar，使宿主无论安装顺序如何都能自洽。
 */
val uilibFontRuntime by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}
dependencies {
    uilibFontRuntime("asia.quanhuzeyu.uilib:font-adapter:${uilib_version}:java8") {
        isTransitive = false
    }
}

// UILib 字体文件（fonts/**、unicode/**）位于 host 制品中，而 font-adapter 只带
// runtime/font/**。ResourceFonts 通过 ResourceManager 从 qz_uilib 域读取这些字体，
// 因此必须把 host 制品里的 assets/qz_uilib/** 也打进本 jar，否则启动即 FileNotFoundException。
val uilibHostAssets by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}
dependencies {
    uilibHostAssets("asia.quanhuzeyu.uilib:minecraft-host:${uilib_version}:development-java8") {
        isTransitive = false
    }
}

/*
 * 合并分发：把 UILib 核心（club.heiqi.uilib 包下类 + shadow 重定位依赖）直接打进本模组 jar，
 * 不再依赖 mods 目录里的独立核心模组（qz_uilib-core-java8.jar）。核心类与本工程宿主类零重叠
 * （核心 MC 无关、本工程为宿主适配），可安全合并。核心的 assets 走小写化 staging（见下），
 * 不在此处引入——核心 jar 内资源是混合大小写，1.12.2 ResourceLocation 小写化查找会 404。
 */
val uilibCore by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}
dependencies {
    // 合并进 jar 的 core 用本地重建版（含 FontTextService 止血兜底）。
    // 原因：治本（FontResourcePreparation 候选回退）单独不足以覆盖 font="default" 候选为空——
    // 已发布 beta5 core 的 candidates(style) 不回退 defaults，设置界面会崩（stableReplacement 抛异常）；
    // 止血版 candidates(style) 在 chosen 为空时回退 defaults/全部具名字体，才不崩。
    // 产出：Qz-UILib-Core 目录 `gradlew coreLegacyJar`。
    // 开源发布：把含止血的 core 发布到 maven（mavenLocal 或 -PuilibRepository）后，可改回坐标依赖
    //   uilibCore("asia.quanhuzeyu.uilib:core:${uilib_version}:java8") { isTransitive = false }
    uilibCore(files("../Qz-UILib-Core/build/libs/qz_uilib-${uilib_version}-core-java8.jar"))
}

/*
 * MC 1.12.2 的资源条目必须全小写：资源查找一律经过 ResourceLocation，其构造器
 * 强制把路径转小写（1.7.10 保留大小写）。core 制品的字体常量是混合大小写
 * （noto/NotoSansArabic.ttf 等），jar 条目若保留混合大小写，查找永远 404
 * （实机崩溃：qz_uilib:fonts/noto/notosansarabic.ttf；unifont-16.0.04.otf
 * 恰好全小写才先活下来）。
 *
 * 实现：先把两个 UILib 制品里的 assets/qz_uilib/ 下全部条目以全小写路径解压到
 * build/staged，再让 Jar 任务消费该目录。不用 CopySpec.eachFile 改条目名——
 * 本工程 Kotlin DSL 下 eachFile 的 Action/Closure 重载解析会脚本编译失败；
 * 纯 java.util.zip 解压没有 DSL 推断问题。lowercase() 为语言环境无关小写化。
 * 只适用于资产条目——class 条目（freetype 字节码）大小写敏感，严禁走这里。
 *
 * 警告：本文件的块注释里严禁出现「斜杠+两个星号」连排 token（即 KDoc 起始符）——
 * Gradle 8.9 的 Kotlin DSL 编译器遇到注释内的该 token 会静默丢弃其后全部脚本代码，
 * 不报任何编译错误（本工程实际踩过：stageUILibAssets 等任务整段消失）。写路径通配
 * 时用「目录/ 下全部条目」或拆开的星号规避。
 */
val uilibStagedAssetsDir = layout.buildDirectory.dir("staged/qz_uilib-assets")

val stageUILibAssets by tasks.registering {
    val outDir = uilibStagedAssetsDir
    val fontRuntimeArtifacts = uilibFontRuntime
    val hostArtifacts = uilibHostAssets
    val coreArtifacts = uilibCore
    inputs.files(fontRuntimeArtifacts, hostArtifacts, coreArtifacts)
    outputs.dir(outDir)
    doLast {
        val dest = outDir.get().asFile
        dest.deleteRecursively()
        dest.mkdirs()
        val artifacts = ArrayList<File>()
        artifacts.addAll(fontRuntimeArtifacts.files)
        artifacts.addAll(hostArtifacts.files)
        artifacts.addAll(coreArtifacts.files)
        artifacts.forEach { artifact ->
            val zip = ZipFile(artifact)
            try {
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (!entry.isDirectory && entry.name.startsWith("assets/qz_uilib/")) {
                        val target = File(dest, entry.name.lowercase())
                        target.parentFile.mkdirs()
                        zip.getInputStream(entry).use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                }
            } finally {
                zip.close()
            }
        }
    }
}

tasks.withType<Jar>().configureEach {
    dependsOn(stageUILibAssets)
    // 字体运行时（index.txt + LWJGL3 绑定 jar）与字体/unicode 数据；
    // staged 目录条目已全小写，与 ResourceLocation 的小写化查找一致。
    from(uilibStagedAssetsDir)
    // 字体引擎实现（host.font.freetype.*）。
    // 这些类依赖 LWJGL3，本工程无法编译，但也不需要编译：
    // IsolatedFontEngine 用私有 BindingLoader 在隔离 classloader 里按字节加载它们，
    // 与游戏主 classpath 上的 LWJGL2 互不干扰。因此直接搬运字节码。
    from({ uilibFontRuntime.map { zipTree(it) } }) {
        // 注意：不含 IsolatedFontEngine 自身——本工程有同类的源码编译版本，
        // 混入上游字节码会造成重复类。这里只搬运依赖 LWJGL3 的 freetype 实现。
        include("club/heiqi/uilib/host/font/freetype/**")
    }
    // 合并分发：UILib 核心类（club.heiqi.uilib 包下及 shadow 重定位依赖）搬进本 jar，
    // 移除对独立核心模组的依赖。只取 class 条目；核心的 assets 走小写化 staging，
    // 不在此引入（核心 jar 内资源混合大小写，1.12.2 小写化查找会 404）。
    from({ uilibCore.map { zipTree(it) } }) {
        include("club/**")
    }
}

tasks.withType<Jar> {
    manifest {
        val attributeMap = mutableMapOf<String, String>()
        if (use_access_transformer.toBoolean()) {
            attributeMap["FMLAT"] = archives_base_name + "_at.cfg"
        }
        if (use_mixins.toBoolean()) {
            // MixinBooter 鑷繁瀹夎 MixinTweaker锛沵od 鍐嶅０鏄?TweakClass 浼氳 Cleanroom
            // 褰撴垚棰濆鐨?cascading tweaker 澶勭悊锛堟棩蹇楀疄璇侊細"Cascading tweaker ... from
            // Qz-Miner-1.12.2-5.5.1.jar"锛夛紝骞跺共鎵版甯哥殑 @Mod 鍙戠幇銆?
            // 鍙０鏄庝富閰嶇疆锛宔arly 閰嶇疆鐢?QzMinerEarlyMixinLoader 璧?IEarlyMixinLoader 鐧昏銆?
            attributeMap["MixinConfigs"] = "mixins.${archives_base_name}.json,mixins.qz_uilib.host.json,mixins.qz_miner.early.json"
        }
        attributes(attributeMap)
    }
}

idea {
    module {
        inheritOutputDirs = true
    }
    project {
        settings {
            runConfigurations {
                add(Gradle("1. Run Client").apply {
                    setProperty("taskNames", listOf("runClient"))
                })
                add(Gradle("2. Run Server").apply {
                    setProperty("taskNames", listOf("runServer"))
                })
            }
            compiler.javac {
                afterEvaluate {
                    javacAdditionalOptions = "-encoding utf8"
                    moduleJavacAdditionalOptions = mutableMapOf(
                        (project.name + ".main") to tasks.compileJava.get().options.compilerArgs.joinToString(" ") { "\"$it\"" }
                    )
                }
            }
        }
    }
}

apply(from = "gradle/network-version.gradle.kts")

tasks.named("processIdeaSettings").configure {
    dependsOn("injectTags")
}

// 鍩虹嚎 268 涓祴璇曟槸鍙墽琛岃鏍硷紝鐩存帴绉绘锛涘畠浠渶瑕?JUnit4 涓庣湡瀹炵殑 UILib/MC 绫昏矾寰勩€?
// 鑰佹瀯寤哄彧鍦ㄦ祴璇曢噷鐢ㄥ埌浜?MC 瀹㈡埛绔簨浠剁被鍨嬶紝鍥犳娴嬭瘯涔熼渶甯︿笂 patched MC 涓?host 鍒跺搧銆?
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("asia.quanhuzeyu.uilib:core:${uilib_version}:java8") { isTransitive = false }
}

tasks.withType<Test>().configureEach {
    // QzUiLibArtifactContractTest 渚濊禆璇ュ睘鎬ф牳瀵瑰疄闄呰В鏋愬埌鐨?UILib 鐗堟湰銆?
    systemProperty("qz.uilib.version", uilib_version)
    useJUnit()
    maxHeapSize = "2g"
    // 1.12.2 鐨?Minecraft 璧勬簮锛堝０闊?璇█/瑁呴グ鎬ц祫婧愶級鍦?RFG 涓鎷嗗埌鍗曠嫭鐩綍锛?
    // 瀹冧滑鍙備笌 Blocks/Items/SoundType 绛夐潤鎬佸垵濮嬪寲锛岀己澶变細璁╃函 JVM 娴嬭瘯鐩存帴
    // ExceptionInInitializerError锛屽洜姝ゅ繀椤绘寕鍒版祴璇曡繍琛屾椂绫昏矾寰勪笂銆?
    classpath += files(layout.buildDirectory.dir("resources/patchedMc"))
    classpath += files(layout.buildDirectory.dir("resources/mcLauncher"))
    // 1.12.2 瑕佹眰鍏?Bootstrap.register() 鎵嶈兘璇?Blocks/Items/Sounds銆傛祴璇曠被甯哥敤
    // static final Block 瀛楁锛屽洜姝ゅ紩瀵煎繀椤绘棭浜庢祴璇曠被鑷韩鐨?<clinit>锛?
    // JVM 浼氬厛鍒濆鍖栫埗绫伙紝鏁呯敱 MinecraftBootstrappedTest 鐨勯潤鎬佸潡鎵挎媴锛堣 testsupport锛夈€?
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

// 璇婃柇锛氬鍑?compileTestJava 鐨勭湡瀹?classpath锛堣法鐗堟湰绉绘鏈熼€愭潯鏀舵暃閿欒鐢級銆?
tasks.register("dumpTestCp") {
    val outFile = layout.buildDirectory.file("port/testcp.txt")
    doLast {
        val f = outFile.get().asFile
        f.parentFile.mkdirs()
        f.writeText(
            tasks.named<JavaCompile>("compileTestJava").get()
                .classpath.joinToString(File.pathSeparator) { it.absolutePath }
        )
    }
}


// 诊断：导出 compileJava 真实 classpath（beta 版本对齐时逐条收敛用）
tasks.register("dumpCp") {
    val outFile = layout.buildDirectory.file("port/cp.txt")
    doLast {
        val f = outFile.get().asFile
        f.parentFile.mkdirs()
        f.writeText(tasks.named<JavaCompile>("compileJava").get().classpath.joinToString(File.pathSeparator) { it.absolutePath })
    }
}
