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
 * Sandbox double of {@code mmud.scripting.Persons} (ADR-0002 §3): resolves a currently-playing person,
 * preserving the live proxy's playing-set semantics (§2). Holds no live entity.
 */
public final class SandboxPersons
{
  private final SandboxWorld world;

  public SandboxPersons(SandboxWorld world)
  {
    this.world = world;
  }

  public SandboxPerson find(String name)
  {
    return world.findPlayingPerson(name);
  }
}
