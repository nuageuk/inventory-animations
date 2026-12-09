#!/usr/bin/env python3
"""Breaks each production safeguard in turn and checks that the test suite notices.

    python qa/mutation_check.py [--list] [--check] [--only ID[,ID...]] [--results FILE]

For every mutant in qa/mutants.py it applies the change to a source file, compiles the production code, and only then runs the whole test suite.
A mutant is counted as

    killed          the code compiled and at least one test failed an assertion (the failing tests are listed)
    SURVIVED        the code compiled and every test passed: a safeguard no test depends on
    COMPILE FAILURE the mutant does not compile; this says nothing about the tests and is never counted as killed
    NOT APPLIED     the text to change is not in the source exactly once; the mutant is out of date and must be fixed
    NOT CLASSIFIED  the test run failed without a compile error or a failing test (a build problem), also not counted as killed

Two mutants that would produce byte-identical sources, and those listed as equivalent in behaviour in qa/mutants.py, are duplicates:
the first is run and the later ones are listed as such.

Before the first mutant, the unmodified code is compiled and tested (the control, which must pass). Every source is restored from a copy kept in memory
after each mutant, and its hash is compared with the hash taken at the start, so a run that was interrupted or went wrong is noticed rather than trusted.
It needs src/main to be clean (committed) and refuses to start otherwise.

    --list      print the mutants (and which are duplicates) and exit
    --check     only apply and compile each mutant, without running the tests: shows which mutants are out of date or do not compile
    --only      run only the mutants with these ids (Q = original, X = audit, P = sprite provider, D = defensive fixes, R = drinking duration)
    --results   also write the report to this file (default: qa/mutation-results.txt)
    --no-control  skip the control run of the unmodified code
    --mutants   use another mutant list. `--mutants qa/selftest_mutants.py` checks this tool: it must report the verdict that file states for each of its mutants

The exit status is 0 only when no mutant survived, none failed to apply or was left unclassified, and the sources are intact.
"""
import argparse
import datetime
import hashlib
import os
import re
import subprocess
import sys
import time

sys.dont_write_bytecode = True
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HERE = os.path.dirname(os.path.abspath(__file__))
import importlib.util  # noqa: E402

SRC = os.path.join("src", "main")
MUTANTS = EQUIVALENT = EXPECTED = None


def load_mutants(path):
    """Loads MUTANTS (and EQUIVALENT, and EXPECTED where a file states the verdict each mutant must get) from a mutant list."""
    global MUTANTS, EQUIVALENT, EXPECTED
    spec = importlib.util.spec_from_file_location("mutant_list", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    MUTANTS = module.MUTANTS
    EQUIVALENT = getattr(module, "EQUIVALENT", {})
    EXPECTED = getattr(module, "EXPECTED", {})

GRADLE = os.path.join(ROOT, "gradlew.bat" if os.name == "nt" else "gradlew")
COMPILE_ERROR = re.compile(r"Task :compile(Test)?Java FAILED|error: ")
FAILED_TEST = re.compile(r"^(\S+) > (\S+) FAILED", re.M)


def run(cmd, **kwargs):
    return subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True, **kwargs)


def gradle(*args):
    result = run([GRADLE, *args, "--offline"])
    return result.returncode, result.stdout + result.stderr


def sources():
    found = {}
    for folder, _, names in os.walk(os.path.join(ROOT, SRC)):
        for name in names:
            path = os.path.join(folder, name)
            found[os.path.relpath(path, ROOT).replace(os.sep, "/")] = open(path, "rb").read()
    return found


def digest(content):
    return hashlib.sha256(content).hexdigest()


def mutated(original, old, new):
    """The source with `old` replaced by `new`, or None if `old` is not in it exactly once. Line ends are kept as they were."""
    text = original.decode("utf-8")
    crlf = "\r\n" in text
    text = text.replace("\r\n", "\n")
    if text.count(old) != 1:
        return None
    text = text.replace(old, new)
    return (text.replace("\n", "\r\n") if crlf else text).encode("utf-8")


def resolved_runelite():
    code, out = gradle("dependencies", "--configuration", "testRuntimeClasspath", "-q")
    for line in out.splitlines():
        if "net.runelite:client:" in line:
            return line.strip().lstrip("+\\- |").strip()
    return "not found in the dependency report"


def plan(selected):
    """The mutants to run, each with its mutated source, and the duplicates that are left out."""
    originals = sources()
    seen = {}
    runnable, duplicates = [], []
    for ident, group, name, path, old, new in MUTANTS:
        if ident in EQUIVALENT:
            duplicates.append((ident, name, EQUIVALENT[ident] + ", equivalent in behaviour"))
            continue
        if path not in originals:
            runnable.append((ident, group, name, path, None))
            continue
        content = mutated(originals[path], old, new)
        if content is None:
            runnable.append((ident, group, name, path, None))
            continue
        key = (path, digest(content))
        if key in seen:
            duplicates.append((ident, name, seen[key]))
        else:
            seen[key] = ident
            runnable.append((ident, group, name, path, content))
    if selected:
        runnable = [m for m in runnable if m[0] in selected]
    return originals, runnable, duplicates


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--list", action="store_true")
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--only")
    parser.add_argument("--results", default=os.path.join(ROOT, "qa", "mutation-results.txt"))
    parser.add_argument("--no-control", action="store_true")
    parser.add_argument("--mutants", default=os.path.join(HERE, "mutants.py"), help="the mutant list to use (qa/selftest_mutants.py checks this tool itself)")
    args = parser.parse_args()
    load_mutants(args.mutants)
    selected = set(args.only.split(",")) if args.only else None

    ids = [m[0] for m in MUTANTS]
    if len(ids) != len(set(ids)):
        sys.exit("mutants.py has a repeated id")

    originals, runnable, duplicates = plan(selected)
    if args.list:
        for ident, group, name, path, content in runnable:
            print("%s  [%s]  %s%s" % (ident, group, name, "" if content is not None else "   (does not apply)"))
        for ident, name, first in duplicates:
            print("%s  duplicate of %s: %s" % (ident, first, name))
        print("%d unique mutants, %d duplicates" % (len(runnable), len(duplicates)))
        return 0

    if run(["git", "status", "--porcelain", "--", SRC]).stdout.strip():
        sys.exit("src/main has uncommitted changes; commit or stash them first")

    report = []

    def say(line=""):
        print(line, flush=True)
        report.append(line)

    head = run(["git", "rev-parse", "--short", "HEAD"]).stdout.strip()
    branch = run(["git", "rev-parse", "--abbrev-ref", "HEAD"]).stdout.strip()
    say("Mutation check %s on %s at %s" % (datetime.datetime.now().strftime("%Y-%m-%d %H:%M"), branch, head))
    say("RuneLite resolved: " + resolved_runelite())
    say("%d unique mutants (%d duplicates left out)" % (len(runnable), len(duplicates)))
    for ident, name, first in duplicates:
        say("  %s duplicates %s: %s" % (ident, first, name))
    say()

    problems = 0
    if not args.no_control and not args.check:
        code, out = gradle("test")
        say("control (unmodified code) => %s" % ("passed" if code == 0 else "FAILED, so no result below can be trusted"))
        if code != 0:
            problems += 1
            say(out[-1500:])
            return finish(args, report, 1, {}, originals)
        say()

    counts = {}
    verdicts = {}
    started = time.time()
    for ident, group, name, path, content in runnable:
        t0 = time.time()
        failing = []
        if content is None:
            verdict = "NOT APPLIED"
        else:
            full = os.path.join(ROOT, path)
            try:
                open(full, "wb").write(content)
                code, out = gradle("compileJava", "-q")
                if code != 0:
                    verdict = "COMPILE FAILURE"
                elif args.check:
                    verdict = "applies and compiles"
                else:
                    code, out = gradle("test")
                    failing = sorted(set("%s.%s" % (cls.rsplit(".", 1)[-1], test) for cls, test in FAILED_TEST.findall(out)))
                    if code == 0:
                        verdict = "SURVIVED"
                    elif COMPILE_ERROR.search(out):
                        verdict = "COMPILE FAILURE"
                    elif failing:
                        verdict = "killed"
                    else:
                        verdict = "NOT CLASSIFIED"
            finally:
                open(full, "wb").write(originals[path])
            if digest(open(full, "rb").read()) != digest(originals[path]):
                say("%s => the source could not be restored; stopping" % ident)
                return finish(args, report, 1, counts, originals)
        counts[verdict] = counts.get(verdict, 0) + 1
        verdicts[ident] = verdict
        detail = ""
        if verdict == "killed":
            detail = " by %d: %s%s" % (len(failing), "; ".join(failing[:3]), " ..." if len(failing) > 3 else "")
        say("%s  %-28s %s => %s%s  (%d s)" % (ident, "[" + group + "]", name, verdict, detail, time.time() - t0))

    say()
    say("elapsed %d min" % ((time.time() - started) / 60))
    if EXPECTED:
        wrong = [i for i, v in verdicts.items() if i in EXPECTED and EXPECTED[i] != v]
        say("self-test of the tool: " + ("every mutant got the verdict it was written for" if not wrong else "WRONG verdict for " + ", ".join(wrong)))
        return finish(args, report, 1 if wrong else 0, counts, originals)
    bad = counts.get("SURVIVED", 0) + counts.get("NOT APPLIED", 0) + counts.get("NOT CLASSIFIED", 0)
    return finish(args, report, 1 if bad else 0, counts, originals)


def finish(args, report, status, counts, originals):
    current = sources()
    intact = current == originals and not run(["git", "status", "--porcelain", "--", SRC]).stdout.strip()
    summary = "SUMMARY: " + ", ".join("%d %s" % (n, v) for v, n in sorted(counts.items())) if counts else "SUMMARY: nothing was run"
    report.append(summary)
    report.append("sources restored exactly: " + ("yes (every file byte-identical, git reports src/main clean)" if intact else "NO"))
    print(summary)
    print(report[-1])
    if not intact:
        status = 1
    if not args.check and not EXPECTED:
        with open(args.results, "w", encoding="utf-8", newline="\n") as handle:
            handle.write("\n".join(report) + "\n")
    return status


if __name__ == "__main__":
    sys.exit(main())
