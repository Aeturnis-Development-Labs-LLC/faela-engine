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
 * Sandbox double of {@code mmud.scripting.Items} (ADR-0002 §3): creates a sandbox-local, unallocated item
 * with a synthetic id (no DB row), matching production's "transient item, not yet allocated" semantics.
 */
public final class SandboxItems
{
  private final SandboxWorld world;

  public SandboxItems(SandboxWorld world)
  {
    this.world = world;
  }

  public SandboxItem createItem(int itemdefnr)
  {
    return world.createItem(itemdefnr);
  }
}
