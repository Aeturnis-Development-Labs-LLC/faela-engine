/*
 *  Copyright (C) 2013 maartenl
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package mmud.scripting.sandbox;

import java.util.ArrayList;
import java.util.List;

import mmud.exceptions.PersonNotFoundException;

/**
 * Sandbox double of {@code mmud.scripting.entities.Room} (ADR-0002 §3): standalone, holding no live entity,
 * reading through and mutating only via {@link SandboxWorld}. Mirrors the production {@code Room} surface —
 * the six directional exits, description/picture (mutable) and title/image (read-only), attributes, room
 * messaging, and item membership.
 */
public final class SandboxRoom
{
  private final EntityRef ref;
  private final SandboxWorld world;

  SandboxRoom(EntityRef ref, SandboxWorld world)
  {
    this.ref = ref;
    this.world = world;
  }

  long id()
  {
    return ref.roomId();
  }

  public Long getId()
  {
    return ref.roomId();
  }

  public SandboxRoom getWest()
  {
    return exit("WEST");
  }

  public SandboxRoom getEast()
  {
    return exit("EAST");
  }

  public SandboxRoom getNorth()
  {
    return exit("NORTH");
  }

  public SandboxRoom getSouth()
  {
    return exit("SOUTH");
  }

  public SandboxRoom getUp()
  {
    return exit("UP");
  }

  public SandboxRoom getDown()
  {
    return exit("DOWN");
  }

  public void setWest(SandboxRoom newroom)
  {
    setExit("WEST", newroom);
  }

  public void setEast(SandboxRoom newroom)
  {
    setExit("EAST", newroom);
  }

  public void setNorth(SandboxRoom newroom)
  {
    setExit("NORTH", newroom);
  }

  public void setSouth(SandboxRoom newroom)
  {
    setExit("SOUTH", newroom);
  }

  public void setUp(SandboxRoom newroom)
  {
    setExit("UP", newroom);
  }

  public void setDown(SandboxRoom newroom)
  {
    setExit("DOWN", newroom);
  }

  public String getDescription()
  {
    return world.descriptionOf(ref);
  }

  public void setDescription(String contents)
  {
    world.applyEffect(SideEffect.setRoomDescription(ref, contents));
  }

  public String getPicture()
  {
    return world.pictureOf(ref);
  }

  public void setPicture(String contents)
  {
    world.applyEffect(SideEffect.setRoomPicture(ref, contents));
  }

  public String getTitle()
  {
    return world.titleOf(ref);
  }

  public String getImage()
  {
    return world.imageOf(ref);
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

  public void sendMessage(String targetname, String message)
  {
    String occupant = requirePresent(targetname);
    world.applyEffect(SideEffect.messagePerson(EntityRef.person(occupant), message));
  }

  public void sendMessage(String message)
  {
    world.applyEffect(SideEffect.messageRoom(ref, message));
  }

  public void sendMessageExcl(String targetname, String message)
  {
    String occupant = requirePresent(targetname);
    world.applyEffect(SideEffect.messageRoomExcl(ref, occupant, message));
  }

  public SandboxItem[] getItems(Long itemdefid)
  {
    List<SandboxItem> result = new ArrayList<>();
    for (Integer itemId : world.inventoryOf(ref))
    {
      if (world.itemdefOf(itemId) == itemdefid)
      {
        result.add(world.itemDouble(itemId));
      }
    }
    return result.toArray(new SandboxItem[0]);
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

  private SandboxRoom exit(String direction)
  {
    Long destination = world.exitOf(ref, direction);
    return destination == null ? null : world.roomDouble(destination);
  }

  private void setExit(String direction, SandboxRoom newroom)
  {
    world.applyEffect(SideEffect.setRoomExit(ref, direction, newroom == null ? null : newroom.id()));
  }

  private String requirePresent(String targetname)
  {
    // Mirror Room.retrievePerson: the target must be a person present in THIS room (room membership,
    // case-insensitive), not merely someone in the global playing-set. Returns the canonical occupant name.
    String occupant = world.resolveOccupant(ref, targetname);
    if (occupant == null)
    {
      throw new PersonNotFoundException("Person " + targetname + " not found.");
    }
    return occupant;
  }
}
