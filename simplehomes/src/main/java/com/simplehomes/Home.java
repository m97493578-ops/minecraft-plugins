package com.simplehomes;

/** One saved home location. The world is stored by name. */
public record Home(String world, double x, double y, double z, float yaw, float pitch) {
}
