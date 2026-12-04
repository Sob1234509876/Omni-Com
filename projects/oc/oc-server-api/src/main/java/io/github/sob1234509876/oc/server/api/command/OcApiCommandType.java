package io.github.sob1234509876.oc.server.api.command;

/**
 * The command vocabulary the game engine accepts. Each constant pairs with a
 * fixed payload slot set on {@link OcApiCommand}; see its javadoc for the
 * per-type exactly-one semantics.
 */
public enum OcApiCommandType {
    MOVE,
    BUILD,
    PRODUCE,
    ATTACK,
    ATTACK_MOVE,
    TRAIN,
    ACTION,
    TRANSFER,
    LOAD,
    UNLOAD,
    PORTAL,
    INSTRUCTION_SET,
    INSTRUCTION_CANCEL

}
