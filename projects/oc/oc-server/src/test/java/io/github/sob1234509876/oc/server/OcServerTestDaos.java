package io.github.sob1234509876.oc.server;

import io.github.sob1234509876.oc.server.api.command.OcServerApiCommand;
import io.github.sob1234509876.oc.server.api.command.OcServerApiCommandDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuilding;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiBuildingDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDoc;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiPortalDocDao;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntity;
import io.github.sob1234509876.oc.server.api.entity.OcServerApiEntityDao;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstruction;
import io.github.sob1234509876.oc.server.api.instruction.OcServerApiInstructionDao;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayer;
import io.github.sob1234509876.oc.server.api.player.OcServerApiPlayerDao;
import io.github.sob1234509876.oc.server.api.world.OcServerApiWorld;
import io.github.sob1234509876.oc.server.api.world.OcServerApiWorldDao;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// In-memory DAO stubs for the pure unit tests: they mirror the Mongo upsert-by-id semantics and
// the derived finder methods without any Mongo, so the engine service runs end to end inside a
// plain JUnit test.
public final class OcServerTestDaos {

    private OcServerTestDaos() {
    }

    public static final class MapPlayerDao implements OcServerApiPlayerDao {

        public final Map<Long, OcServerApiPlayer> players = new LinkedHashMap<>();

        @Override
        public <S extends OcServerApiPlayer> S save(S entity) {
            players.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcServerApiPlayer> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcServerApiPlayer> findById(Long id) {
            return Optional.ofNullable(players.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return players.containsKey(id);
        }

        @Override
        public Iterable<OcServerApiPlayer> findAll() {
            return List.copyOf(players.values());
        }

        @Override
        public Iterable<OcServerApiPlayer> findAllById(Iterable<Long> ids) {
            var out = new ArrayList<OcServerApiPlayer>();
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
        public void delete(OcServerApiPlayer entity) {
            players.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                players.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcServerApiPlayer> entities) {
            for (var e : entities)
                players.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            players.clear();
        }

        @Override
        public List<OcServerApiPlayer> findByCurrentDimensionId(long currentDimensionId) {
            return players.values().stream()
                    // currentDimensionId is @Nullable (players not yet in the world match nothing).
                    .filter(p -> p.getCurrentDimensionId() != null
                            && currentDimensionId == p.getCurrentDimensionId())
                    .toList();
        }

        @Override
        public List<OcServerApiPlayer> findByJoinTimeAfter(long joinTime) {
            return players.values().stream()
                    .filter(p -> p.getJoinTime() > joinTime)
                    .toList();
        }
    }

    public static final class MapWorldDao implements OcServerApiWorldDao {

        public final Map<String, OcServerApiWorld> worlds = new LinkedHashMap<>();

        @Override
        public <S extends OcServerApiWorld> S save(S entity) {
            worlds.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcServerApiWorld> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcServerApiWorld> findById(String id) {
            return Optional.ofNullable(worlds.get(id));
        }

        @Override
        public boolean existsById(String id) {
            return worlds.containsKey(id);
        }

        @Override
        public Iterable<OcServerApiWorld> findAll() {
            return List.copyOf(worlds.values());
        }

        @Override
        public Iterable<OcServerApiWorld> findAllById(Iterable<String> ids) {
            var out = new ArrayList<OcServerApiWorld>();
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
        public void delete(OcServerApiWorld entity) {
            worlds.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends String> ids) {
            for (var id : ids)
                worlds.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcServerApiWorld> entities) {
            for (var e : entities)
                worlds.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            worlds.clear();
        }

        @Override
        public List<OcServerApiWorld> findBySeed(long seed) {
            return worlds.values().stream()
                    .filter(w -> seed == w.getSeed())
                    .toList();
        }
    }

    public static final class MapEntityDao implements OcServerApiEntityDao {

        public final Map<Long, OcServerApiEntity> entities = new LinkedHashMap<>();

        @Override
        public <S extends OcServerApiEntity> S save(S entity) {
            entities.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcServerApiEntity> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcServerApiEntity> findById(Long id) {
            return Optional.ofNullable(entities.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return entities.containsKey(id);
        }

        @Override
        public Iterable<OcServerApiEntity> findAll() {
            return List.copyOf(entities.values());
        }

        @Override
        public Iterable<OcServerApiEntity> findAllById(Iterable<Long> ids) {
            var out = new ArrayList<OcServerApiEntity>();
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
        public void delete(OcServerApiEntity entity) {
            entities.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                entities.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcServerApiEntity> removed) {
            for (var e : removed)
                entities.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            entities.clear();
        }

        @Override
        public List<OcServerApiEntity> findByDimensionIdOrderById(long dimensionId) {
            return entities.values().stream()
                    .filter(e -> dimensionId == e.getDimensionId())
                    .sorted(Comparator.comparingLong(OcServerApiEntity::getId))
                    .toList();
        }

        @Override
        public List<OcServerApiEntity> findByDimensionIdAndXBetweenAndYBetween(long dimensionId,
                double minX, double maxX, double minY, double maxY) {
            return entities.values().stream()
                    .filter(e -> dimensionId == e.getDimensionId()
                            && e.getX() >= minX && e.getX() < maxX
                            && e.getY() >= minY && e.getY() < maxY)
                    .sorted(Comparator.comparingLong(OcServerApiEntity::getId))
                    .toList();
        }
    }

    // The placed portal documents' in-memory twin (the real one talks to the ocServerApiPortal
    // collection).
    public static final class MapPortalDocDao implements OcServerApiPortalDocDao {

        public final Map<Long, OcServerApiPortalDoc> portalDocs = new LinkedHashMap<>();
        public int saves;
        public int deletes;

        @Override
        public <S extends OcServerApiPortalDoc> S save(S entity) {
            saves++;
            portalDocs.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcServerApiPortalDoc> Iterable<S> saveAll(Iterable<S> entities) {
            for (var s : entities)
                save(s);

            return entities;
        }

        @Override
        public Optional<OcServerApiPortalDoc> findById(Long id) {
            return Optional.ofNullable(portalDocs.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return portalDocs.containsKey(id);
        }

        @Override
        public Iterable<OcServerApiPortalDoc> findAll() {
            return List.copyOf(portalDocs.values());
        }

        @Override
        public Iterable<OcServerApiPortalDoc> findAllById(Iterable<Long> ids) {
            var out = new LinkedList<OcServerApiPortalDoc>();

            for (var id : ids)
                findById(id).ifPresent(out::add);

            return out;
        }

        @Override
        public long count() {
            return portalDocs.size();
        }

        @Override
        public void deleteById(Long id) {
            deletes++;
            portalDocs.remove(id);
        }

        @Override
        public void delete(OcServerApiPortalDoc entity) {
            deleteById(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                deleteById(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcServerApiPortalDoc> entities) {
            for (var e : entities)
                delete(e);
        }

        @Override
        public void deleteAll() {
            portalDocs.clear();
        }

        @Override
        public List<OcServerApiPortalDoc> findAllByOrderByIdAsc() {
            return portalDocs.values().stream().sorted(Comparator.comparingLong(OcServerApiPortalDoc::getId)).toList();
        }
    }

    public static final class MapBuildingDao implements OcServerApiBuildingDao {

        public final Map<Long, OcServerApiBuilding> buildings = new LinkedHashMap<>();

        @Override
        public <S extends OcServerApiBuilding> S save(S entity) {
            buildings.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcServerApiBuilding> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcServerApiBuilding> findById(Long id) {
            return Optional.ofNullable(buildings.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return buildings.containsKey(id);
        }

        @Override
        public Iterable<OcServerApiBuilding> findAll() {
            return List.copyOf(buildings.values());
        }

        @Override
        public Iterable<OcServerApiBuilding> findAllById(Iterable<Long> ids) {
            var out = new ArrayList<OcServerApiBuilding>();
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
        public void delete(OcServerApiBuilding entity) {
            buildings.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                buildings.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcServerApiBuilding> entities) {
            for (var e : entities)
                buildings.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            buildings.clear();
        }

        @Override
        public List<OcServerApiBuilding> findByDimensionIdOrderById(long dimensionId) {
            return buildings.values().stream()
                    .filter(b -> dimensionId == b.getDimensionId())
                    .sorted(Comparator.comparingLong(OcServerApiBuilding::getId))
                    .toList();
        }

        @Override
        public List<OcServerApiBuilding> findByDimensionIdAndXBetweenAndYBetween(long dimensionId,
                long minX, long maxX, long minY, long maxY) {
            return buildings.values().stream()
                    .filter(b -> dimensionId == b.getDimensionId()
                            && b.getX() >= minX && b.getX() < maxX
                            && b.getY() >= minY && b.getY() < maxY)
                    .sorted(Comparator.comparingLong(OcServerApiBuilding::getId))
                    .toList();
        }
    }

    public static final class MapCommandDao implements OcServerApiCommandDao {

        public final Map<Long, OcServerApiCommand> commands = new LinkedHashMap<>();

        @Override
        public <S extends OcServerApiCommand> S save(S entity) {
            commands.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public <S extends OcServerApiCommand> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcServerApiCommand> findById(Long id) {
            return Optional.ofNullable(commands.get(id));
        }

        @Override
        public boolean existsById(Long id) {
            return commands.containsKey(id);
        }

        @Override
        public Iterable<OcServerApiCommand> findAll() {
            return List.copyOf(commands.values());
        }

        @Override
        public Iterable<OcServerApiCommand> findAllById(Iterable<Long> ids) {
            var out = new ArrayList<OcServerApiCommand>();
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
        public void delete(OcServerApiCommand entity) {
            commands.remove(entity.getId());
        }

        @Override
        public void deleteAllById(Iterable<? extends Long> ids) {
            for (var id : ids)
                commands.remove(id);
        }

        @Override
        public void deleteAll(Iterable<? extends OcServerApiCommand> entities) {
            for (var e : entities)
                commands.remove(e.getId());
        }

        @Override
        public void deleteAll() {
            commands.clear();
        }

        @Override
        public List<OcServerApiCommand> findByPlayerIdOrderById(long playerId) {
            return commands.values().stream()
                    .filter(c -> playerId == c.getPlayerId())
                    .sorted(Comparator.comparingLong(OcServerApiCommand::getId))
                    .toList();
        }
    }

    public static final class MapInstructionDao implements OcServerApiInstructionDao {

        public final Map<String, OcServerApiInstruction> instructions = new LinkedHashMap<>();

        @Override
        public <S extends OcServerApiInstruction> S save(S entity) {
            instructions.put(entity.getName(), entity);
            return entity;
        }

        @Override
        public <S extends OcServerApiInstruction> Iterable<S> saveAll(Iterable<S> entities) {
            for (var e : entities)
                save(e);
            return entities;
        }

        @Override
        public Optional<OcServerApiInstruction> findById(String name) {
            return Optional.ofNullable(instructions.get(name));
        }

        @Override
        public boolean existsById(String name) {
            return instructions.containsKey(name);
        }

        @Override
        public Iterable<OcServerApiInstruction> findAll() {
            return List.copyOf(instructions.values());
        }

        @Override
        public Iterable<OcServerApiInstruction> findAllById(Iterable<String> names) {
            var out = new ArrayList<OcServerApiInstruction>();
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
        public void delete(OcServerApiInstruction entity) {
            instructions.remove(entity.getName());
        }

        @Override
        public void deleteAllById(Iterable<? extends String> names) {
            for (var name : names)
                instructions.remove(name);
        }

        @Override
        public void deleteAll(Iterable<? extends OcServerApiInstruction> entities) {
            for (var e : entities)
                instructions.remove(e.getName());
        }

        @Override
        public void deleteAll() {
            instructions.clear();
        }

        @Override
        public List<OcServerApiInstruction> findByMode(String mode) {
            return instructions.values().stream()
                    .filter(i -> mode.equals(i.getMode()))
                    .toList();
        }
    }

}
