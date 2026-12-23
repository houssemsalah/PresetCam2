# build.sh <repo> <classes out> [settings file]
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
G=/root/.gradle/caches/modules-2/files-2.1; J=$(find $G/org.jetbrains.kotlin/{kotlin-compiler-embeddable,kotlin-stdlib,kotlin-script-runtime,kotlin-daemon-embeddable}/2.2.21 $G/org.jetbrains.kotlin/kotlin-reflect/1.6.10 $G/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.8.0 $G/org.jetbrains/annotations/13.0 /root/.gradle/wrapper/dists -name "*.jar" \( -name "kotlin-*2.2.21.jar" -o -name "kotlin-reflect-1.6.10.jar" -o -name "kotlinx-coroutines-core-jvm-1.8.0.jar" -o -name "annotations-13.0.jar" -o -name "trove4j*.jar" \) | tr '\n' ':')
STD=$(find $G/org.jetbrains.kotlin/kotlin-stdlib/2.2.21 -name "kotlin-stdlib-2.2.21.jar")
rm -rf $2; mkdir -p $2
java -Xmx1g -cp "$J" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -nowarn -cp $STD -d $2 $1/app/src/main/java/com/presetcam/domain/raw src/Bench.kt ${3:-src/SettingsOld.kt}
