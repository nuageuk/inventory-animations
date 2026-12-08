# QA tooling

This branch is the release candidate (`main`) plus tooling that is not part of the plugin.
`src/main` is identical to `main`; check with `git diff main -- src/main`.

## Mutation check

`qa/mutation-check.sh` breaks each production safeguard in turn, runs the test suite, and reports whether any test failed.
A mutant that survives means a safeguard has no test that depends on it. It restores the sources afterwards and needs a clean `src/main`.

```
bash qa/mutation-check.sh
```

Each line prints `killed` (a test failed, which is wanted) or `SURVIVED`.
The mutants cover restoration (opacity guard, parent change, interface hidden, end of animation, shutdown), cancellation (new item, other clicks,
drag, stall by time and by frames), and the shared interpolation (easing, premultiplied alpha, drain threshold and style).
Add a mutant here whenever a safeguard is added to `src/main`.

## Stress and timing

`StressTest` prints timings for a full inventory of ghosts and for idle frames. Run it with
`./gradlew test --tests com.inventoryanimations.StressTest -i`. The numbers come from a headless software canvas and
say nothing about client frame rate. The first lines it prints include JIT warm-up, so repeat the run before reading them.
