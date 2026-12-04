package io.github.sob1234509876.oc.collection;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Entry point of the collection library: one factory for every observable shape. The default
 * factories back with {@link ArrayList}, {@link LinkedHashSet}, {@link LinkedHashMap} and
 * {@link ArrayDeque}, so iteration order is deterministic (insertion order); the {@code over}
 * factories wrap an existing collection instead — keep the backing collection private, because
 * mutations that bypass the wrapper fire no events. The {@code unmodifiable} factories return a
 * read-only view whose subscriptions still receive the source's events.
 */
public final class Occ {

    // Static factory namespace only; never instantiated.
    private Occ() {}

    public static <E> OccObservableList<E> list() {
        return new DefaultOccObservableList<>(new ArrayList<>());
    }

    public static <E> OccObservableSet<E> set() {
        return new DefaultOccObservableSet<>(new LinkedHashSet<>());
    }

    public static <K, V> OccObservableMap<K, V> map() {
        return new DefaultOccObservableMap<>(new LinkedHashMap<>());
    }

    public static <E> OccObservableQueue<E> queue() {
        return new DefaultOccObservableQueue<>(new ArrayDeque<>());
    }

    public static <V> OccObservableValue<V> value(@Nullable V v) {
        return new DefaultOccObservableValue<>(v);
    }

    public static <E> OccObservableList<E> overList(@NonNull List<E> backing) {
        return new DefaultOccObservableList<>(backing);
    }

    public static <E> OccObservableSet<E> overSet(@NonNull Set<E> backing) {
        return new DefaultOccObservableSet<>(backing);
    }

    public static <K, V> OccObservableMap<K, V> overMap(@NonNull Map<K, V> backing) {
        return new DefaultOccObservableMap<>(backing);
    }

    public static <E> OccObservableQueue<E> overQueue(@NonNull Queue<E> backing) {
        return new DefaultOccObservableQueue<>(backing);
    }

    public static <E> OccObservableList<E> unmodifiable(@NonNull OccObservableList<E> occ) {
        return occ instanceof UnmodifiableOccObservableList<E> ? occ : new UnmodifiableOccObservableList<>(occ);
    }

    public static <E> OccObservableSet<E> unmodifiable(@NonNull OccObservableSet<E> occ) {
        return occ instanceof UnmodifiableOccObservableSet<E> ? occ : new UnmodifiableOccObservableSet<>(occ);
    }

    public static <K, V> OccObservableMap<K, V> unmodifiable(@NonNull OccObservableMap<K, V> occ) {
        return occ instanceof UnmodifiableOccObservableMap<K, V> ? occ : new UnmodifiableOccObservableMap<>(occ);
    }

    public static <E> OccObservableQueue<E> unmodifiable(@NonNull OccObservableQueue<E> occ) {
        return occ instanceof UnmodifiableOccObservableQueue<E> ? occ : new UnmodifiableOccObservableQueue<>(occ);
    }

    public static <V> OccObservableValue<V> unmodifiable(@NonNull OccObservableValue<V> occ) {
        return occ instanceof UnmodifiableOccObservableValue<V> ? occ : new UnmodifiableOccObservableValue<>(occ);
    }

}
