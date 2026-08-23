/*
 *  Copyright (C) 2012 maartenl
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package mmud.scripting.sandbox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import mmud.database.enums.Wearing;
import mmud.database.enums.Wielding;
import mmud.exceptions.PersonNotFoundException;

/**
 * Sandbox double of {@code mmud.scripting.entities.Person} (ADR-0002 §3): a standalone class holding no live
 * entity, reading through and mutating only via {@link SandboxWorld}. Its JS-visible surface mirrors the
 * production {@code Person} method-for-method (parity-enforced), returning {@code Sandbox*} doubles where
 * production returns the live wrappers.
 */
public final class SandboxPerson
{
  private final EntityRef ref;
  private final SandboxWorld world;

  SandboxPerson(EntityRef ref, SandboxWorld world)
  {
    this.ref = ref;
    this.world = world;
  }

  EntityRef ref()
  {
    return ref;
  }

  public String getSex()
  {
    return world.sexOf(ref);
  }

  public String getName()
  {
    return ref.key();
  }

  public SandboxRoom getRoom()
  {
    return world.roomDouble(world.roomIdOf(ref));
  }

  public void setRoom(SandboxRoom room)
  {
    world.applyEffect(SideEffect.move(ref, room.id()));
  }

  public String getGuild()
  {
    return world.guildOf(ref);
  }

  public Integer getMoney()
  {
    return world.moneyOf(ref);
  }

  public boolean transferMoney(Integer newamount, SandboxPerson target)
  {
    // Mirror Person.transferMoney: false (MoneyException) if target null, amount illegal, or insufficient.
    if (target == null || newamount == null || newamount <= 0)
    {
      return false;
    }
    if (world.moneyOf(ref) < newamount)
    {
      return false;
    }
    world.applyEffect(SideEffect.transferMoney(ref, target.ref, newamount));
    return true;
  }

  public void personal(String string)
  {
    world.applyEffect(SideEffect.messageSelf(ref, string));
  }

  public void sendMessage(SandboxPerson toperson, String message)
  {
    if (toperson == null || !Objects.equals(toperson.roomId(), this.roomId()))
    {
      throw new PersonNotFoundException();
    }
    world.applyEffect(SideEffect.messagePerson(toperson.ref, message));
  }

  public void sendMessage(String message)
  {
    world.applyEffect(SideEffect.messageRoom(EntityRef.room(roomId()), message));
  }

  public void sendMessageExcl(String message)
  {
    world.applyEffect(SideEffect.messageRoomExcl(EntityRef.room(roomId()), getName(), message));
  }

  public void sendMessageExcl(SandboxPerson toperson, String message)
  {
    if (toperson == null || !Objects.equals(toperson.roomId(), this.roomId()))
    {
      throw new PersonNotFoundException();
    }
    world.applyEffect(SideEffect.messageRoomExcl(EntityRef.room(roomId()), toperson.getName(), message));
  }

  public SandboxItem wears(String position)
  {
    Wearing.valueOf(position); // mirror production: an invalid position throws IllegalArgumentException.
    Integer itemId = world.wornItem(ref, position);
    return itemId == null ? null : world.itemDouble(itemId);
  }

  public SandboxItem wields(String position)
  {
    Wielding.valueOf(position); // mirror production: an invalid position throws IllegalArgumentException.
    Integer itemId = world.wieldedItem(ref, position);
    return itemId == null ? null : world.itemDouble(itemId);
  }

  public String getAttribute(String name)
  {
    String value = world.attribute(ref, name);
    if (value == null)
    {
      // Mirror production, which dereferences a null attribute (NPE); scripts guard with isAttribute.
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

  public SandboxItem[] findItems(List<String> parsed)
  {
    List<SandboxItem> matches = new ArrayList<>();
    for (Integer itemId : world.inventoryOf(ref))
    {
      if (nameMatches(world.itemNameOf(itemId), parsed))
      {
        matches.add(world.itemDouble(itemId));
      }
    }
    return matches.toArray(new SandboxItem[0]);
  }

  public void removeItem(SandboxItem item)
  {
    world.applyEffect(SideEffect.removeItem(ref, item.id()));
  }

  public SandboxItem[] inventory()
  {
    List<Integer> ids = world.inventoryOf(ref);
    SandboxItem[] result = new SandboxItem[ids.size()];
    for (int i = 0; i < ids.size(); i++)
    {
      result[i] = world.itemDouble(ids.get(i));
    }
    return result;
  }

  private long roomId()
  {
    return world.roomIdOf(ref);
  }

  private static boolean nameMatches(String name, List<String> parsed)
  {
    if (name == null)
    {
      return false;
    }
    String lower = name.toLowerCase(Locale.ROOT);
    for (String token : parsed)
    {
      if (!lower.contains(token.toLowerCase(Locale.ROOT)))
      {
        return false;
      }
    }
    return !parsed.isEmpty();
  }
}
