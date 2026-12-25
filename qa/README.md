# Isolated rescue GameTest

This source is **not** bundled in the normal mod JAR. It creates mock server connections, not two real client computers. It verifies server-side logic and runtime mixin loading. Use a new scratch copy, never an active world.

1. Copy the repository source into a separate temporary checkout, including the Gradle Wrapper and LICENSE.
2. Copy `qa/ReviveGameTest.java` to `src/main/java/com/sharedfate/ReviveGameTest.java` in the scratch copy.
3. In the scratch copy's `src/main/resources/fabric.mod.json`, add `"fabric-gametest": ["com.sharedfate.ReviveGameTest"]` under the existing `entrypoints`.
4. Append to its `build.gradle`:

```groovy
loom {
    runs {
        server {
            vmArg "-Dfabric-api.gametest"
            vmArg "-Dfabric-api.gametest.report-file=reports/revive-gametest.xml"
            runDir "run-gametest"
            programArg "nogui"
        }
    }
}
```

5. Run `gradlew.bat runServer` or `./gradlew runServer` using JDK 25. Use a dedicated scratch run folder per test. The first run may download official Fabric dev-launch dependencies.

Look for `REVIVE_QA_PASS` and `WIPE_QA_PASS`, the test report in the run folder, and a successful process exit. Do not publish logs containing machine or account details.
