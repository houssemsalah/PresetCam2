# run.sh <classes> <out> <cache> : all scenes, 2 at a time
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
STD=$(find /root/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.2.21 -name "kotlin-stdlib-2.2.21.jar")
mkdir -p $2; [ "$3" = "-" ] || mkdir -p $3
R=${DNG:-/tmp/claude-0/s/192139277751/scratchpad/iq/dng}
ls $R | grep -v '\.r' | xargs -P ${P:-2} -n ${N:-3} java -Xmx1700m -cp $1:$STD com.presetcam.domain.raw.Bench $R $2 $3
