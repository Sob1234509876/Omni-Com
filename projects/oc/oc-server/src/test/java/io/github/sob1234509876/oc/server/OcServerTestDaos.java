package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.command.OcApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcApiCommandDao;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcApiBuildingDao;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcApiEntityDao;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstruction;
import io.github.sob1234509876.oc.server.api.instruction.OcApiInstructionDao;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcApiPlayerDao;
import io.github.sob1234509876.oc.server.api.world.OcApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcApiWorldDao;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * In-memory DAO stubs for the pure unit tests: they mirror the Mongo upsert-by-id semantics and the
 * derived finder methods without any Mongo, so the engine service runs end to end inside a plain
 * JUnit test.
 */
public final class OcServerTestDaos {

    private OcServerTestDaos() {
    }

    public static final class MapPlayerDao implements OcApiPlayerDao {

        public final Map<Long, OcApiPlayer> players = new LinkedHashMap<>();

        @Override
        public <S extends OcApiPlayer> S save(S entity) {
            players.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcApiPlayer> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcApiPlayer> findById(Long id) {
            return Optional.ofNullable(players.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return players.containsKey(id);
        }

        @Override
        public Iterable<OcApiPlayer> findAll() {
            return List.copyOf(players.values());
        }

        @Override
        public Iterable<OcApiPlayer> findAllById(Iterable<Long> ids) {
            var out = new ArrayList<OcApiPlayer>();
            for (var id : ids) {
                var found = players.get(id);
                if (found == null)
                    return Collections.emptyList();
                out.add(found);
            }
            return out;
        }

        @Override
        public long count() {
            return players.size();
        }

        @Override
        public void deleteById(Long id) {
            players.remove(id);
        }

        @Override
        public void delete(OcApiPlayer entity) {
            players.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                players.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcApiPlayer> entities) {
            for (var e : entities)
                players.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            players.clear();
        }

        @Override
        public List<OcApiPlayer> findByCurrentDimensionId(long currentDimensionId) {
            return players.values().stream()
                    // currentDimensionId is @Nullable (players not yet in the world match nothing).
                    .filter(p -> p.getCurrentDimensionId() != null
                            && currentDimensionId == p.getCurrentDimensionId())
                    .toList();
        }

        @Override
        public List<OcApiPlayer> findByJoinTimeAfter(long joinTime) {
            return players.values().stream()
                    .filter(p -> p.getJoinTime() > joinTime)
                    .toList();
        }
    }

    public static final class MapWorldDao implements OcApiWorldDao {

        public final Map<String, OcApiWorld> worlds = new LinkedHashMap<>();

        @Override
        public <S extends OcApiWorld> S save(S entity) {
            worlds.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcApiWorld> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcApiWorld> findById(String id) {
            return Optional.ofNullable(worlds.get(id));
        }

        @Override
        public boolean existsById(String id) {
            return worlds.containsKey(id);
        }

        @Override
        public Iterable<OcApiWorld> findAll() {
            return List.copyOf(worlds.values());
        }

        @Override
        public Iterable<OcApiWorld> findAllById(Iterable<String> ids) {
            var out = new ArrayList<OcApiWorld>();
            for (var id : ids) {
                var found = worlds.get(id);
                if (found == null)
                    return Collections.emptyList();
                out.add(found);
            }
            return out;
        }

        @Override
        public long count() {
            return worlds.size();
        }

        @Override
        public void deleteById(String id) {
            worlds.remove(id);
        }

        @Override
        public void delete(OcApiWorld entity) {
            worlds.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends String> ids) {
            for (var id : ids)
                worlds.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcApiWorld> entities) {
            for (var e : entities)
                worlds.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            worlds.clear();
        }

        @Override
        public List<OcApiWorld> findBySeed(long seed) {
            return worlds.values().stream()
                    .filter(w -> seed == w.getSeed())
                    .toList();
        }
    }

    public static final class MapEntityDao implements OcApiEntityDao {

        public final Map<Long, OcApiEntity> entities = new LinkedHashMap<>();

        @Override
        public <S extends OcApiEntity> S save(S entity) {
            entities.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcApiEntity> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcApiEntity> findById(Long id) {
            return Optional.ofNullable(entities.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return entities.containsKey(id);
        }

        @Override
        public Iterable<OcApiEntity> findAll() {
            return List.copyOf(entities.values());
        }

        @Override
        public Iterable<OcApiEntity> findAllById(Iterable<Long> ids) {
            var out = new ArrayList<OcApiEntity>();
            for (var id : ids) {
                var found = entities.get(id);
                if (found == null)
                    return Collections.emptyList();
                out.add(found);
            }
            return out;
        }

        @Override
        public long count() {
            return entities.size();
        }

        @Override
        public void deleteById(Long id) {
            entities.remove(id);
        }

        @Override
        public void delete(OcApiEntity entity) {
            entities.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                entities.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcApiEntity> removed) {
            for (var e : removed)
                entities.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            entities.clear();
        }

        @Override
        public List<OcApiEntity> findByDimensionIdOrderById(long dimensionId) {
            return entities.values().stream()
                    .filter(e -> dimensionId == e.getDimensionId())
                    .sorted(Comparator.comparingLong(OcApiEntity::getId))
                    .toList();
        }
    }

    public static final class MapBuildingDao implements OcApiBuildingDao {

        public final Map<Long, OcApiBuilding> buildings = new LinkedHashMap<>();

        @Override
        public <S extends OcApiBuilding> S save(S entity) {
            buildings.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcApiBuilding> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcApiBuilding> findById(Long id) {
            return Optional.ofNullable(buildings.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return buildings.containsKey(id);
        }

        @Override
        public Iterable<OcApiBuilding> findAll() {
            return List.copyOf(buildings.values());
        }

        @Override
        public Iterable<OcApiBuilding> findAllById(Iterable<Long> ids) {
            var out = new ArrayList<OcApiBuilding>();
            for (var id : ids) {
                var found = buildings.get(id);
                if (found == null)
                    return Collections.emptyList();
                out.add(found);
            }
            return out;
        }

        @Override
        public long count() {
            return buildings.size();
        }

        @Override
        public void deleteById(Long id) {
            buildings.remove(id);
        }

        @Override
        public void delete(OcApiBuilding entity) {
            buildings.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                buildings.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcApiBuilding> entities) {
            for (var e : entities)
                buildings.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            buildings.clear();
        }

        @Override
        public List<OcApiBuilding> findByDimensionIdOrderById(long dimensionId) {
            return buildings.values().stream()
                    .filter(b -> dimensionId == b.getDimensionId())
                    .sorted(Comparator.comparingLong(OcApiBuilding::getId))
                    .toList();
        }
    }

    public static final class MapCommandDao implements OcApiCommandDao {

        public final Map<Long, OcApiCommand> commands = new LinkedHashMap<>();

        @Override
        public <S extends OcApiCommand> S save(S entity) {
            commands.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcApiCommand> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcApiCommand> findById(Long id) {
            return Optional.ofNullable(commands.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return commands.containsKey(id);
        }

        @Override
        public Iterable<OcApiCommand> findAll() {
            return List.copyOf(commands.values());
        }

        @Override
        public Iterable<OcApiCommand> findAllById(Iterable<Long> ids) {
            var out = new ArrayList<OcApiCommand>();
            for (var id : ids) {
                var found = commands.get(id);
                if (found == null)
                    return Collections.emptyList();
                out.add(found);
            }
            return out;
        }

        @Override
        public long count() {
            return commands.size();
        }

        @Override
        public void deleteById(Long id) {
            commands.remove(id);
        }

        @Override
        public void delete(OcApiCommand entity) {
            commands.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                commands.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcApiCommand> entities) {
            for (var e : entities)
                commands.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            commands.clear();
        }

        @Override
        public List<OcApiCommand> findByPlayerIdOrderById(long playerId) {
            return commands.values().stream()
                    .filter(c -> playerId == c.getPlayerId())
                    .sorted(Comparator.comparingLong(OcApiCommand::getId))
                    .toList();
        }
    }

    public static final class MapInstructionDao implements OcApiInstructionDao {

        public final Map<String, OcApiInstruction> instructions = new LinkedHashMap<>();

        @Override
        public <S extends OcApiInstruction> S save(S entity) {
            instructions.put(entity.getName(), entity);
            return entity;
        }

        @Override
        public <S extends OcApiInstruction> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcApiInstruction> findById(String name) {
            return Optional.ofNullable(instructions.get(name));
        }

        @Override
        public boolean existsById(String name) {
            return instructions.containsKey(name);
        }

        @Override
        public Iterable<OcApiInstruction> findAll() {
            return List.copyOf(instructions.values());
        }

        @Override
        public Iterable<OcApiInstruction> findAllById(Iterable<String> names) {
            var out = new ArrayList<OcApiInstruction>();
            for (var name : names) {
                var found = instructions.get(name);
                if (found == null)
                    return Collections.emptyList();
                out.add(found);
            }
            return out;
        }

        @Override
        public long count() {
            return instructions.size();
        }

        @Override
        public void deleteById(String name) {
            instructions.remove(name);
        }

        @Override
        public void delete(OcApiInstruction entity) {
            instructions.remove(entity.getName());
        }

        @Override
        public void deleteAllById(Iterable<? extends String> names) {
            for (var name : names)
                instructions.remove(name);
        }

        @Override
        public void deleteAll(Iterable<? extends OcApiInstruction> entities) {
            for (var e : entities)
                instructions.remove(e.getName());
        }

        @Override
        public void deleteAll() {
            instructions.clear();
        }

        @Override
        public List<OcApiInstruction> findByMode(String mode) {
            return instructions.values().stream()
                    .filter(i -> mode.equals(i.getMode()))
                    .toList();
        }
    }

}
