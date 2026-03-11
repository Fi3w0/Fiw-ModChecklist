package dev.fiw.modsapi.freeze;

/**
 * Stores the position where a player was frozen so they can be teleported back if they move.
 */
public record FreezeState(double x, double y, double z, float yaw, float pitch, long freezeTime) {}
