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
 * Sandbox double of the production {@code mmud.scripting.World} proxy (ADR-0002 §3): read-only world-wide
 * attribute lookup. Named {@code SandboxWorldProxy} to avoid collision with {@link SandboxWorld}, which is
 * the internal overlay/journal authority (the ADR overloads "SandboxWorld" for both roles).
 */
public final class SandboxWorldProxy
{
  private final SandboxWorld world;

  public SandboxWorldProxy(SandboxWorld world)
  {
    this.world = world;
  }

  public String getAttribute(String name)
  {
    return world.worldAttribute(name);
  }
}
