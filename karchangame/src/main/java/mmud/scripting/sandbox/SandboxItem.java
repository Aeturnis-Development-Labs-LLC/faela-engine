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
 * Sandbox double of {@code mmud.scripting.entities.Item} (ADR-0002 §3): standalone, holding no live entity,
 * reading through and mutating only via {@link SandboxWorld}. Mirrors the production {@code Item} surface.
 */
public final class SandboxItem
{
  private final EntityRef ref;
  private final SandboxWorld world;

  SandboxItem(EntityRef ref, SandboxWorld world)
  {
    this.ref = ref;
    this.world = world;
  }

  int id()
  {
    return ref.itemId();
  }

  public Integer getId()
  {
    return ref.itemId();
  }

  public Long getItemdef()
  {
    return world.itemdefOf(ref.itemId());
  }

  public String getName()
  {
    return world.itemNameOf(ref.itemId());
  }

  public String getDescription()
  {
    return world.itemDescriptionOf(ref.itemId());
  }

  public String getAttribute(String name)
  {
    String value = world.attribute(ref, name);
    if (value == null)
    {
      throw new NullPointerException("attribute " + name + " not set");
    }
    return value;
  }

  public void setAttribute(String name, String value)
  {
    world.applyEffect(SideEffect.setAttribute(ref, name, value));
  }

  public boolean isAttribute(String name)
  {
    return world.isAttribute(ref, name);
  }

  public boolean removeAttribute(String name)
  {
    boolean existed = world.isAttribute(ref, name);
    world.applyEffect(SideEffect.removeAttribute(ref, name));
    return existed;
  }

  public SandboxItem addItem(SandboxItem item)
  {
    if (item == null || !world.itemExists(item.id()))
    {
      return null;
    }
    world.applyEffect(SideEffect.addItem(ref, item.id()));
    return item;
  }

  public void removeItem(SandboxItem item)
  {
    world.applyEffect(SideEffect.removeItem(ref, item.id()));
  }
}
