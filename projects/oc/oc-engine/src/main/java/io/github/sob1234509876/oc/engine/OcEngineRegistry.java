package io.github.sob1234509876.oc.engine;

import lombok.NonNull;
import io.github.sob1234509876.oc.collection.Occ;
import io.github.sob1234509876.oc.collection.OccObservableMap;
import io.github.sob1234509876.oc.collection.OccSubscription;
import io.github.sob1234509876.oc.engine.api.OcEngineApiRegistry;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Implementation of {@link OcEngineApiRegistry}: a name keyed observable registry. The backing store
 * is an {@link Occ#map()}, so every mutation fires the observable map events the server subscribes
 * to; this class is a thin delegating wrapper because the Occ default implementation is
 * package private on purpose.
 *
 * @param <R> the registered entry type
 */
@Getter
public class OcEngineRegistry<R> implements OcEngineApiRegistry<R> {

    @Getter(lombok.AccessLevel.NONE)
    @NonNull
    private final OccObservableMap<String, R> backing = Occ.map();

    @Override
    public @NonNull BiConsumer<@Nullable String, R> getOnPut() {
        return backing.getOnPut();
    }

    @Override
    public @NonNull BiConsumer<@Nullable String, R> getOnRemove() {
        return backing.getOnRemove();
    }

    @Override
    public @NonNull OccSubscription subscribeOnPut(@NonNull BiConsumer<? super String, ? super R> listener) {
        return backing.subscribeOnPut(listener);
    }

    @Override
    public @NonNull OccSubscription subscribeOnRemove(@NonNull BiConsumer<? super String, ? super R> listener) {
        return backing.subscribeOnRemove(listener);
    }

    @Override
    public int size() {
        return backing.size();
    }

    @Override
    public boolean isEmpty() {
        return backing.isEmpty();
    }

    @Override
    public boolean containsKey(Object key) {
        return backing.containsKey(key);
    }

    @Override
    public boolean containsValue(Object value) {
        return backing.containsValue(value);
    }

    @Override
    public R get(Object key) {
        return backing.get(key);
    }

    @Override
    public R put(String key, R value) {
        return backing.put(key, value);
    }

    @Override
    public R remove(Object key) {
        return backing.remove(key);
    }

    @Override
    public void putAll(@NonNull Map<? extends String, ? extends R> source) {
        backing.putAll(source);
    }

    @Override
    public void clear() {
        backing.clear();
    }

    @Override
    public @NonNull Set<String> keySet() {
        return backing.keySet();
    }

    @Override
    public @NonNull Collection<R> values() {
        return backing.values();
    }

    @Override
    public @NonNull Set<Entry<String, R>> entrySet() {
        return backing.entrySet();
    }

    @Override
    public R getOrDefault(Object key, R defaultValue) {
        return backing.getOrDefault(key, defaultValue);
    }

    @Override
    public void forEach(BiConsumer<? super String, ? super R> action) {
        backing.forEach(action);
    }

    @Override
    public void replaceAll(BiFunction<? super String, ? super R, ? extends R> function) {
        backing.replaceAll(function);
    }

    @Override
    public R putIfAbsent(String key, R value) {
        return backing.putIfAbsent(key, value);
    }

    @Override
    public boolean remove(Object key, Object value) {
        return backing.remove(key, value);
    }

    @Override
    public boolean replace(String key, R oldValue, R newValue) {
        return backing.replace(key, oldValue, newValue);
    }

    @Override
    public R replace(String key, R value) {
        return backing.replace(key, value);
    }

    @Override
    public R computeIfAbsent(String key, @NonNull Function<? super String, ? extends R> mappingFunction) {
        return backing.computeIfAbsent(key, mappingFunction);
    }

    @Override
    public R computeIfPresent(String key,
            @NonNull BiFunction<? super String, ? super R, ? extends R> remappingFunction) {
        return backing.computeIfPresent(key, remappingFunction);
    }

    @Override
    public R compute(String key, @NonNull BiFunction<? super String, ? super R, ? extends R> remappingFunction) {
        return backing.compute(key, remappingFunction);
    }

    @Override
    public R merge(String key, @NonNull R value,
            @NonNull BiFunction<? super R, ? super R, ? extends R> remappingFunction) {
        return backing.merge(key, value, remappingFunction);
    }

    @Override
    public String toString() {
        return backing.toString();
    }
}
