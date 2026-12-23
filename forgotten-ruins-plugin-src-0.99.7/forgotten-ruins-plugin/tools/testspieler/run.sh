cd /home/claude/t; J=$(ls /home/claude/srv/versions/*/*.jar); CP="$J:/home/claude/build/classes:$(find /home/claude/srv/libraries -name '*.jar' | tr '\n' ':')"
rm -rf out; mkdir out; /usr/lib/jvm/java-25-openjdk-amd64/bin/javac -nowarn -cp "$CP" -d out src/t/T.java 2>&1 | grep -A5 error && exit 1
cp plugin.yml out; (cd out; jar cf /home/claude/srv/plugins/FRTest.jar . 2>/dev/null)
cd /home/claude/srv; rm -f plugins/forgotten*; cp /home/claude/build/dist/forgotten_ruins-0.99.7.jar plugins/; rm -rf world* plugins/ForgottenRuins 
mkdir -p plugins/ForgottenRuins; cp /mnt/user-data/uploads/886d8e97-balance.yml plugins/ForgottenRuins/balance.yml
printf 'online-mode=false\nlevel-seed=4711\nview-distance=5\nsimulation-distance=5\nspawn-protection=0\nmax-tick-time=-1\nsync-chunk-writes=false\npause-when-empty-seconds=-1\n' > server.properties
timeout ${1:-900} /usr/lib/jvm/java-25-openjdk-amd64/bin/java -Xmx5G $JOPT -jar paper.jar --nogui > log.txt 2>&1
grep -E '##|Exception|ERROR|SEVERE|WARN.*orgotten' log.txt | cut -c1-330 | head -150
