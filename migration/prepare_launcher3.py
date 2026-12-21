"""Prepare the pinned Apache-licensed Launcher3 source for a separate Android build.

Original source and notices are retained, and the previous Fluent beta is untouched.
"""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

root = Path(sys.argv[1])
package = "app.fluentlauncher.migration"
original = "com.jasonkung.launcher3"
android = "{http://schemas.android.com/apk/res/android}"
ET.register_namespace("android", android[1:-1])

# Distinguish the experimental install from both original Launcher3 and Fluent beta.
for path in root.rglob("*"):
    if not path.is_file() or path.suffix not in (".java", ".xml"):
        continue
    text = path.read_text(encoding="utf-8")
    new_text = text.replace(original + ".permission.", package + ".permission.")
    new_text = new_text.replace("com.android.launcher.permission.INSTALL_SHORTCUT", package + ".permission.INSTALL_SHORTCUT")
    new_text = new_text.replace(original + ".settings", package + ".settings")
    new_text = new_text.replace('"' + original + '"', '"' + package + '"') if path.suffix == ".java" else new_text
    if path.name == "strings.xml":
        new_text = re.sub(r'(<string name="application_name">).*?(</string>)', r'\g<1>Fluent Launcher Migration\g<2>', new_text)
    if new_text != text:
        path.write_text(new_text, encoding="utf-8")

manifest = root / "AndroidManifest.xml"
tree = ET.parse(manifest, parser=ET.XMLParser(target=ET.TreeBuilder(insert_comments=True)))
node = tree.getroot()
node.attrib.pop("package", None)
for permission in node.findall("permission"):
    # Private launcher permissions must not reference removed Android system groups.
    permission.attrib.pop(android + "permissionGroup", None)
    if (permission.get(android + "name") == package + ".permission.INSTALL_SHORTCUT"
            or permission.get(android + "protectionLevel") == "signatureOrSystem"):
        permission.set(android + "protectionLevel", "signature")
for sdk in node.findall("uses-sdk"):
    node.remove(sdk)
app = node.find("application")
for component in app:
    if component.tag not in ("activity", "activity-alias", "receiver", "service", "provider"):
        continue
    name = component.get(android + "name", "")
    if name.startswith("."):
        component.set(android + "name", original + name)
    if component.tag in ("activity", "activity-alias"):
        component.set(android + "exported", "true" if component.find("intent-filter") is not None else "false")
    elif component.tag in ("receiver", "service", "provider"):
        component.set(android + "exported", "false")
app.set(android + "name", original + ".app.AppController")
tree.write(manifest, encoding="utf-8", xml_declaration=True)

(root / "upstream-build.gradle.txt").write_text((root / "build.gradle").read_text(), encoding="utf-8")
(root / "settings.gradle").write_text("""pluginManagement {
    repositories {
        google()
        maven { url = uri('https://maven-central.storage-download.googleapis.com/maven2/') }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri('https://maven-central.storage-download.googleapis.com/maven2/') }
        mavenCentral()
        maven { url = uri('https://jitpack.io') }
    }
}
rootProject.name = 'FluentLauncherMigration'
""", encoding="utf-8")

(root / "build.gradle").write_text("""plugins {
    id 'com.android.application' version '8.13.2'
}

android {
    namespace 'com.jasonkung.launcher3'
    compileSdk 36

    defaultConfig {
        applicationId 'app.fluentlauncher.migration'
        minSdk 31
        targetSdk 36
        versionCode 3
        versionName '0.3-migration'
        vectorDrawables.useSupportLibrary = true
    }

    sourceSets {
        main {
            manifest.srcFile 'AndroidManifest.xml'
            java.srcDirs = ['src', 'WallpaperPicker/src']
            res.srcDirs = ['res', 'WallpaperPicker/res']
        }
    }

    buildFeatures {
        buildConfig true
    }

    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += ['META-INF/LICENSE.txt', 'META-INF/NOTICE.txt', 'LICENSE.txt']
    }
}

dependencies {
    implementation 'com.jakewharton.threetenabp:threetenabp:1.0.4'
    implementation 'com.jakewharton:butterknife:8.4.0'
    annotationProcessor 'com.jakewharton:butterknife-compiler:8.4.0'
    implementation 'com.android.support:support-compat:26.1.0'
    implementation 'com.android.support:recyclerview-v7:26.1.0'
    implementation 'com.android.support:appcompat-v7:26.1.0'
    implementation 'com.github.javiersantos:PiracyChecker:1.0.2'
    implementation 'com.melnykov:floatingactionbutton:1.3.0'
    implementation 'com.afollestad.material-dialogs:core:0.9.4.3'
}

// Legacy annotation processor compatibility; confined to the Java compiler process.
tasks.withType(JavaCompile).configureEach {
    options.fork = true
    options.forkOptions.jvmArgs += [
        '--add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.comp=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.main=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.model=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.processing=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED',
        '--add-exports=jdk.compiler/com.sun.tools.javac.jvm=ALL-UNNAMED',
    ]
}
""", encoding="utf-8")
(root / "gradle.properties").write_text("org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8 --add-exports=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.comp=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.main=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.model=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.processing=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED --add-exports=jdk.compiler/com.sun.tools.javac.jvm=ALL-UNNAMED\nandroid.useAndroidX=false\nandroid.nonFinalResIds=false\nandroid.nonTransitiveRClass=false\n", encoding="utf-8")
