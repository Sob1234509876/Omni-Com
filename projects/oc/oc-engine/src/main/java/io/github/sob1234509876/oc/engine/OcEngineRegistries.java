package io.github.sob1234509876.oc.engine;

import lombok.NonNull;
import io.github.sob1234509876.oc.engine.api.OcEngineApiEngine;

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
 * Implementation of {@link io.github.sob1234509876.oc.engine.api.OcEngineApiEngine.OcEngineApiRegistries}:
 * the class keyed registry-of-registries the engine exposes. Keys are content interface {@link Class}
 * objects ({@code OcEngineApiEntity.class}, {@code OcEngineApiInstruction.class}, ...), values are the
 * per kind {@link OcEngineApiRegistry} instances. Backed by an {@link Occ#map()} like every engine
 * state store, so registry-of-registry changes are observable too.
 */
@Getter
public class OcEngineRegistries implements OcEngineApiEngine.OcEngineApiRegistries {

    @Getter(lombok.AccessLevel.NONE)
    @NonNull
    private final OccObservableMap<Class<?>, OcEngineApiRegistry<?>> backing = Occ.map();

    @Override
    public @NonNull BiConsumer<@Nullable Class<?>, OcEngineApiRegistry<?>> getOnPut() {
        return backing.getOnPut();
    }

    @Override
    public @NonNull BiConsumer<@Nullable Class<?>, OcEngineApiRegistry<?>> getOnRemove() {
        return backing.getOnRemove();
    }

    @Override
    public @NonNull OccSubscription subscribeOnPut(
            @NonNull BiConsumer<? super Class<?>, ? super OcEngineApiRegistry<?>> listener) {
        return backing.subscribeOnPut(listener);
    }

    @Override
    public @NonNull OccSubscription subscribeOnRemove(
            @NonNull BiConsumer<? super Class<?>, ? super OcEngineApiRegistry<?>> listener) {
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
    public OcEngineApiRegistry<?> get(Object key) {
        return backing.get(key);
    }

    @Override
    public OcEngineApiRegistry<?> put(Class<?> key, OcEngineApiRegistry<?> value) {
        return backing.put(key, value);
    }

    @Override
    public OcEngineApiRegistry<?> remove(Object key) {
        return backing.remove(key);
    }

    @Override
    public void putAll(@NonNull Map<? extends Class<?>, ? extends OcEngineApiRegistry<?>> source) {
        backing.putAll(source);
    }

    @Override
    public void clear() {
        backing.clear();
    }

    @Override
    public @NonNull Set<Class<?>> keySet() {
        return backing.keySet();
    }

    @Override
    public @NonNull Collection<OcEngineApiRegistry<?>> values() {
        return backing.values();
    }

    @Override
    public @NonNull Set<Entry<Class<?>, OcEngineApiRegistry<?>>> entrySet() {
        return backing.entrySet();
    }

    @Override
    public OcEngineApiRegistry<?> getOrDefault(Object key, OcEngineApiRegistry<?> defaultValue) {
        return backing.getOrDefault(key, defaultValue);
    }

    @Override
    public void forEach(BiConsumer<? super Class<?>, ? super OcEngineApiRegistry<?>> action) {
        backing.forEach(action);
    }

    @Override
    public void replaceAll(BiFunction<? super Class<?>, ? super OcEngineApiRegistry<?>, ? extends OcEngineApiRegistry<?>> function) {
        backing.replaceAll(function);
    }

    @Override
    public OcEngineApiRegistry<?> putIfAbsent(Class<?> key, OcEngineApiRegistry<?> value) {
        return backing.putIfAbsent(key, value);
    }

    @Override
    public boolean remove(Object key, Object value) {
        return backing.remove(key, value);
    }

    @Override
    public boolean replace(Class<?> key, OcEngineApiRegistry<?> oldValue, OcEngineApiRegistry<?> newValue) {
        return backing.replace(key, oldValue, newValue);
    }

    @Override
    public OcEngineApiRegistry<?> replace(Class<?> key, OcEngineApiRegistry<?> value) {
        return backing.replace(key, value);
    }

    @Override
    public OcEngineApiRegistry<?> computeIfAbsent(Class<?> key,
            @NonNull Function<? super Class<?>, ? extends OcEngineApiRegistry<?>> mappingFunction) {
        return backing.computeIfAbsent(key, mappingFunction);
    }

    @Override
    public OcEngineApiRegistry<?> computeIfPresent(Class<?> key,
            @NonNull BiFunction<? super Class<?>, ? super OcEngineApiRegistry<?>, ? extends OcEngineApiRegistry<?>> remappingFunction) {
        return backing.computeIfPresent(key, remappingFunction);
    }

    @Override
    public OcEngineApiRegistry<?> compute(Class<?> key,
            @NonNull BiFunction<? super Class<?>, ? super OcEngineApiRegistry<?>, ? extends OcEngineApiRegistry<?>> remappingFunction) {
        return backing.compute(key, remappingFunction);
    }

    @Override
    public OcEngineApiRegistry<?> merge(Class<?> key, @NonNull OcEngineApiRegistry<?> value,
            @NonNull BiFunction<? super OcEngineApiRegistry<?>, ? super OcEngineApiRegistry<?>, ? extends OcEngineApiRegistry<?>> remappingFunction) {
        return backing.merge(key, value, remappingFunction);
    }

    @Override
    public String toString() {
        return backing.toString();
    }
}
