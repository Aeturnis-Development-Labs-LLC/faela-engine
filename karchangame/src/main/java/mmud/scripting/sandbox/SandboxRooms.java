/*
 *  Copyright (C) 2013 maartenl
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package mmud.scripting.sandbox;

/**
 * Sandbox double of {@code mmud.scripting.Rooms} (ADR-0002 §3): resolves a room by id. Holds no live entity.
 */
public final class SandboxRooms
{
  private final SandboxWorld world;

  public SandboxRooms(SandboxWorld world)
  {
    this.world = world;
  }

  public SandboxRoom find(Long id)
  {
    return id == null ? null : world.findRoom(id);
  }
}
