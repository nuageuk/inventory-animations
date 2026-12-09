"""Mutants that check qa/mutation_check.py itself: python qa/mutation_check.py --mutants qa/selftest_mutants.py

Each is written to get one particular verdict, which the tool compares with EXPECTED: one that is caught by a test, one that no test can notice,
one that does not compile, and one that does not apply. Run it after changing the tool; it also shows that the sources are restored afterwards.
"""
SLOTS = "src/main/java/com/inventoryanimations/InventorySlots.java"
PLUGIN = "src/main/java/com/inventoryanimations/InventoryAnimationsPlugin.java"

MUTANTS = [
    ("S1", "self-test", "a safeguard that a test depends on (shutdown keeps animations)", PLUGIN, "\t\t\tstopping.restoreAll();\n", ""),
    ("S2", "self-test", "a change that does not alter behaviour (an extra space)", SLOTS, "static boolean isBanking(Client client)", "static  boolean isBanking(Client client)"),
    ("S3", "self-test", "a change that does not compile", SLOTS, "static boolean isBanking(Client client)", "static boolean isBanking(Client client) bad syntax"),
    ("S4", "self-test", "a change to text that is not in the source", SLOTS, "this text is not in the source", "anything"),
    ("S5", "self-test", "the same source as S2, so a duplicate", SLOTS, "static boolean isBanking(Client client)", "static  boolean isBanking(Client client)"),
]

EXPECTED = {"S1": "killed", "S2": "SURVIVED", "S3": "COMPILE FAILURE", "S4": "NOT APPLIED"}
