# Building the jar
Option A (no install): push this folder to a new GitHub repo, open the Actions tab,
run "Build mod jar", then download the `neon-water-jar` artifact. Use neon-water-0.2.0.jar
(not the -sources jar).

Option B (local): install JDK 21 + Gradle 8.12, then in this folder run `gradle build`.
The jar appears in build/libs/neon-water-0.2.0.jar.

Install: Fabric Loader 0.16+ and Fabric API for Minecraft 1.21.4, then drop the jar in your mods folder.
