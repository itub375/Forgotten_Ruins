#!/bin/bash
SRC=/home/claude/src/forgotten-ruins-plugin/src/main/java
OUT=/home/claude/build/classes
CP=$(find /mnt/user-data/uploads/MC-test/libraries -name '*.jar' | tr '\n' ':')
rm -rf "$OUT"; mkdir -p "$OUT"
find "$SRC" -name '*.java' > /home/claude/build/sources.txt
/usr/lib/jvm/java-25-openjdk-amd64/bin/javac --release 25 -encoding UTF-8 -nowarn -Xmaxerrs 200 -cp "$CP" -d "$OUT" @/home/claude/build/sources.txt 2>&1 | grep -v '^Picked up\|^Note:' || true
find "$OUT" -name '*.class' | wc -l
