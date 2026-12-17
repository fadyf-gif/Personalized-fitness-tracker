#!/usr/bin/env bash
# Plays scripted demo runs of Journey to Fitness on the CI emulator and captures screenshots + logs.
set -u
mkdir -p shots
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard || true

adb logcat -c
adb shell am start -n com.fady.fitness/.MainActivity
sleep 8
adb exec-out screencap -p > shots/00_home.png

run_demo () {
  local name=$1 demo=$2 avatar=$3 seconds=$4 length=${5:-170}
  adb shell am force-stop com.fady.fitness
  adb logcat -c
  adb shell am start -n com.fady.fitness/.game.JourneyActivity --es demo "$demo" --es avatar "$avatar" --es backend "${BACKEND:-default}" --ef length "$length" --ei timescale 12
  local t=0 i=0
  while [ $t -lt "$seconds" ]; do
    sleep 5; t=$((t+5)); i=$((i+1))
    adb exec-out screencap -p > "shots/${name}_$(printf %02d $i).png"
  done
  adb logcat -d > "shots/${name}_logcat.txt"
  adb shell dumpsys gfxinfo com.fady.fitness > "shots/${name}_gfx.txt" || true
  grep -E "FATAL|AndroidRuntime|Filament|Abort message|reason:|Vulkan|vk" "shots/${name}_logcat.txt" | head -80 > "shots/${name}_errors.txt" || true
}

# Intro screen with the 3D avatar preview (no demo: waits on the start screen)
adb shell am force-stop com.fady.fitness
adb shell am start -n com.fady.fitness/.game.JourneyActivity --es backend "${BACKEND:-default}" --es avatar avatar_female_10
for i in 1 2 3 4; do sleep 12; adb exec-out screencap -p > shots/01_intro_$i.png; done
adb logcat -d > shots/01_intro_logcat.txt

run_demo a_healthy_male healthy avatar_male_01 150 300
run_demo b_treats_male unhealthy avatar_male_05 230 520
run_demo c_treats_female unhealthy avatar_female_10 230 520
run_demo d_healthy_female healthy avatar_female_03 150 300
ls -la shots
