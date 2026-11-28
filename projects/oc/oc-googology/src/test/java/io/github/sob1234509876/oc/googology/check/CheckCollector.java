package io.github.sob1234509876.oc.googology.check;

import org.junit.jupiter.api.Assertions;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Shared assertion collector for the ported googology tests. The former self check framework ran every
 * assertion of a section to completion and reported all failures at the end instead of stopping at the
 * first one; the JUnit port keeps that semantics inside a single {@code @Test}: each test owns one
 * collector, records every check into it, and calls {@link #assertAllPassed()} at the end so one red
 * test lists every failed description of its section at once, in the original order and wording.
 *
 * <p>The collector only batches the messages - the verdict itself comes from JUnit Jupiter
 * ({@code Assertions.fail}), never from a hand-rolled counter crossing test boundaries (CODE STYLE
 * section 7). The thrown-exception predicates below replace the per-class copies of the old helpers;
 * the two former checks whose {@code throwsIllegalArgument} deliberately accepted
 * {@code IllegalStateException} as well keep their own wider local helper, so every predicate keeps
 * exactly the catch width it had before the port.
 */
public final class CheckCollector {

    private final List<String> failures = new ArrayList<>();

    /** Records a boolean assertion, keeping the original description verbatim. */
    public void check(String description, boolean condition) {
        if (!condition) {
            failures.add(description);
        }
    }

    /** Equality assertion with the original expected/actual report format. */
    public void equal(String description, Object expected, Object actual) {
        check(description + "（期望 " + expected + "，实际 " + actual + "）", Objects.equals(expected, actual));
    }

    /** Float tolerance assertion, mirroring the former close helper. */
    public void close(String description, float expected, float actual, float tolerance) {
        check(description + "（期望 " + expected + " ± " + tolerance + "，实际 " + actual + "）",
                Math.abs(expected - actual) <= tolerance);
    }

    /**
     * Fails the enclosing test with every collected failure line, or returns silently when all checks
     * of the section held. Called once, at the end of each {@code @Test} method.
     */
    public void assertAllPassed() {
        if (failures.isEmpty()) {
            return;
        }
        StringBuilder message = new StringBuilder();
        message.append(failures.size()).append(" of this section's checks failed:");
        for (String failure : failures) {
            message.append("\n  - ").append(failure);
        }
        Assertions.fail(message.toString());
    }

    // ------------------------------------------------------------------ thrown-exception predicates

    /** True when the action throws exactly {@link IllegalArgumentException}. */
    public static boolean throwsIllegalArgument(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException expected) {
            return true;
        }
    }

    /** True when the action throws exactly {@link IllegalStateException}. */
    public static boolean throwsIllegalState(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalStateException expected) {
            return true;
        }
    }

    /** True when the action throws exactly {@link UnsupportedOperationException}. */
    public static boolean throwsUnsupported(Runnable action) {
        try {
            action.run();
            return false;
        } catch (UnsupportedOperationException expected) {
            return true;
        }
    }

    /** True when the action throws exactly {@link NullPointerException}. */
    public static boolean throwsNullPointer(Runnable action) {
        try {
            action.run();
            return false;
        } catch (NullPointerException expected) {
            return true;
        }
    }
}
