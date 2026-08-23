/*
 *  Copyright (C) 2012 maartenl
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 */
package mmud.scripting.sandbox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The world authority for a single sandbox test-run (ADR-0002 §2): it holds the immutable snapshots, the
 * mutable sandbox-local overlay, and the ordered {@link SideEffect} journal, and is the <b>only</b> writer
 * of either. Doubles ({@link SandboxPerson}/{@link SandboxRoom}/{@link SandboxItem} and the lookup proxies)
 * read through the {@code ...Of}/{@code attribute}/{@code inventory} helpers and mutate <b>exclusively</b>
 * through {@link #applyEffect(SideEffect)} — the single choke-point that updates the overlay and appends the
 * journal atomically, so a state change without a journal entry is not expressible (Invariant 5).
 *
 * <p>This is the ADR's "SandboxWorld" authority; the JS-visible double of the production {@code World}
 * proxy is {@link SandboxWorldProxy}. Nothing here touches JPA, {@code CommunicationService}, a file, or a
 * socket — a test-run is structurally isolated (Invariant 1).
 */
public final class SandboxWorld
{
  private final SandboxSource source;

  // ---- immutable snapshot caches (lazy, stable identity) ----
  private final Map<String, PersonSnapshot> personSnapshots = new HashMap<>();
  private final Set<String> personSnapshotMisses = new HashSet<>();
  private final Map<Long, RoomSnapshot> roomSnapshots = new HashMap<>();
  private final Set<Long> roomSnapshotMisses = new HashSet<>();
  private final Map<Integer, ItemSnapshot> itemSnapshots = new HashMap<>();

  // ---- double caches (one double per target: stable identity + one overlay slice) ----
  private final Map<String, SandboxPerson> personDoubles = new HashMap<>();
  private final Map<Long, SandboxRoom> roomDoubles = new HashMap<>();
  private final Map<Integer, SandboxItem> itemDoubles = new HashMap<>();

  // ---- mutable overlay (private; only applyEffect writes it) ----
  private final Map<EntityRef, Integer> moneyOverlay = new HashMap<>();
  private final Map<EntityRef, Long> roomOverlay = new HashMap<>();
  private final Map<EntityRef, Map<String, String>> attrSet = new HashMap<>();
  private final Map<EntityRef, Set<String>> attrRemoved = new HashMap<>();
  private final Map<EntityRef, Map<String, Long>> exitOverlay = new HashMap<>();
  private final Map<EntityRef, String> descriptionOverlay = new HashMap<>();
  private final Map<EntityRef, String> pictureOverlay = new HashMap<>();
  private final Map<Integer, EntityRef> itemContainer = new HashMap<>(); // current container; null value = unallocated
  private final Set<Integer> itemContainerSeeded = new HashSet<>();
  private final Set<Integer> destroyedItems = new HashSet<>();

  private final List<SideEffect> journal = new ArrayList<>();
  private int nextSyntheticItemId = -1; // created items get clearly-synthetic negative ids

  public SandboxWorld(SandboxSource source)
  {
    this.source = source;
  }

  // =====================================================================================
  // Lookups (production proxy semantics preserved)
  // =====================================================================================

  /** {@code persons.find(name)} — a currently-playing person, or {@code null}. */
  public SandboxPerson findPlayingPerson(String name)
  {
    PersonSnapshot snapshot = personSnapshot(name);
    if (snapshot == null)
    {
      return null;
    }
    return personDouble(name);
  }

  /** {@code rooms.find(id)} — a room, or {@code null}. */
  public SandboxRoom findRoom(long id)
  {
    RoomSnapshot snapshot = roomSnapshot(id);
    if (snapshot == null)
    {
      return null;
    }
    return roomDouble(id);
  }

  /** {@code items.createItem(defnr)} — a sandbox-local unallocated item, or {@code null}. */
  public SandboxItem createItem(int itemdefnr)
  {
    SandboxSource.ItemDefinitionView def = source.findItemDefinition(itemdefnr);
    if (def == null)
    {
      return null;
    }
    int id = nextSyntheticItemId--;
    ItemSnapshot snapshot = new ItemSnapshot(id, def.id(), def.name(), def.description(), Map.of(), null);
    itemSnapshots.put(id, snapshot);
    applyEffect(SideEffect.createItem(id, def.id()));
    return itemDouble(id);
  }

  /** {@code world.getAttribute(name)}. */
  public String worldAttribute(String name)
  {
    return source.worldAttribute(name);
  }

  // =====================================================================================
  // Snapshot materialisation (lazy, cached)
  // =====================================================================================

  PersonSnapshot personSnapshot(String name)
  {
    if (personSnapshots.containsKey(name))
    {
      return personSnapshots.get(name);
    }
    if (personSnapshotMisses.contains(name))
    {
      return null;
    }
    PersonSnapshot snapshot = source.findPlayingPerson(name);
    if (snapshot == null)
    {
      personSnapshotMisses.add(name);
      return null;
    }
    personSnapshots.put(name, snapshot);
    seedInventory(snapshot.inventory(), EntityRef.person(name));
    return snapshot;
  }

  RoomSnapshot roomSnapshot(long id)
  {
    if (roomSnapshots.containsKey(id))
    {
      return roomSnapshots.get(id);
    }
    if (roomSnapshotMisses.contains(id))
    {
      return null;
    }
    RoomSnapshot snapshot = source.findRoom(id);
    if (snapshot == null)
    {
      roomSnapshotMisses.add(id);
      return null;
    }
    roomSnapshots.put(id, snapshot);
    seedInventory(snapshot.items(), EntityRef.room(id));
    return snapshot;
  }

  ItemSnapshot itemSnapshot(int id)
  {
    ItemSnapshot cached = itemSnapshots.get(id);
    if (cached != null)
    {
      return cached;
    }
    ItemSnapshot loaded = source.loadItem(id);
    if (loaded != null)
    {
      itemSnapshots.put(id, loaded);
      if (!itemContainerSeeded.contains(id) && loaded.container() != null)
      {
        itemContainer.put(id, loaded.container());
        itemContainerSeeded.add(id);
      }
    }
    return loaded;
  }

  private void seedInventory(List<Integer> itemIds, EntityRef container)
  {
    for (Integer itemId : itemIds)
    {
      if (!itemContainerSeeded.contains(itemId))
      {
        itemContainer.put(itemId, container);
        itemContainerSeeded.add(itemId);
      }
    }
  }

  // =====================================================================================
  // Double factories (one per target)
  // =====================================================================================

  SandboxPerson personDouble(String name)
  {
    return personDoubles.computeIfAbsent(name, n -> new SandboxPerson(EntityRef.person(n), this));
  }

  SandboxRoom roomDouble(long id)
  {
    return roomDoubles.computeIfAbsent(id, i -> new SandboxRoom(EntityRef.room(i), this));
  }

  SandboxItem itemDouble(int id)
  {
    return itemDoubles.computeIfAbsent(id, i -> new SandboxItem(EntityRef.item(i), this));
  }

  // =====================================================================================
  // Reads (overlay-then-snapshot)
  // =====================================================================================

  long roomIdOf(EntityRef person)
  {
    Long overlaid = roomOverlay.get(person);
    if (overlaid != null)
    {
      return overlaid;
    }
    return requirePerson(person).roomId();
  }

  int moneyOf(EntityRef person)
  {
    Integer overlaid = moneyOverlay.get(person);
    if (overlaid != null)
    {
      return overlaid;
    }
    return requirePerson(person).money();
  }

  String sexOf(EntityRef person)
  {
    return requirePerson(person).sex();
  }

  String guildOf(EntityRef person)
  {
    return requirePerson(person).guild();
  }

  /**
   * The attribute value with overlay-then-snapshot semantics, or {@code null} if unset/removed. Callers that
   * expose {@code getAttribute} replicate production's dereference (which throws on an absent attribute); this
   * helper is the null-tolerant reader behind {@code isAttribute}.
   */
  String attribute(EntityRef ref, String name)
  {
    Set<String> removed = attrRemoved.get(ref);
    if (removed != null && removed.contains(name))
    {
      return null;
    }
    Map<String, String> set = attrSet.get(ref);
    if (set != null && set.containsKey(name))
    {
      return set.get(name);
    }
    Map<String, String> snapshotAttrs = snapshotAttributes(ref);
    return snapshotAttrs == null ? null : snapshotAttrs.get(name);
  }

  boolean isAttribute(EntityRef ref, String name)
  {
    return attribute(ref, name) != null;
  }

  private Map<String, String> snapshotAttributes(EntityRef ref)
  {
    return switch (ref.type())
    {
      case PERSON -> requirePerson(ref).attributes();
      case ROOM -> requireRoom(ref).attributes();
      case ITEM -> requireItem(ref.itemId()).attributes();
    };
  }

  Long exitOf(EntityRef room, String direction)
  {
    Map<String, Long> overlaid = exitOverlay.get(room);
    if (overlaid != null && overlaid.containsKey(direction))
    {
      return overlaid.get(direction);
    }
    return requireRoom(room).exits().get(direction);
  }

  String descriptionOf(EntityRef room)
  {
    if (descriptionOverlay.containsKey(room))
    {
      return descriptionOverlay.get(room);
    }
    return requireRoom(room).description();
  }

  String pictureOf(EntityRef room)
  {
    if (pictureOverlay.containsKey(room))
    {
      return pictureOverlay.get(room);
    }
    return requireRoom(room).picture();
  }

  String titleOf(EntityRef room)
  {
    return requireRoom(room).title();
  }

  String imageOf(EntityRef room)
  {
    return requireRoom(room).image();
  }

  long itemdefOf(int itemId)
  {
    return requireItem(itemId).itemdef();
  }

  String itemNameOf(int itemId)
  {
    return requireItem(itemId).name();
  }

  String itemDescriptionOf(int itemId)
  {
    return requireItem(itemId).description();
  }

  /** Item ids currently contained by {@code container} (overlay-aware), excluding destroyed items. */
  List<Integer> inventoryOf(EntityRef container)
  {
    List<Integer> result = new ArrayList<>();
    for (Map.Entry<Integer, EntityRef> entry : itemContainer.entrySet())
    {
      if (container.equals(entry.getValue()) && !destroyedItems.contains(entry.getKey()))
      {
        result.add(entry.getKey());
      }
    }
    Collections.sort(result);
    return result;
  }

  /**
   * Resolve a person present in {@code room} by name, case-insensitively, mirroring production
   * {@code Room.retrievePerson} — <b>room membership</b>, not the global {@code Persons.find} playing-set.
   * Returns the canonical occupant name, or {@code null} if no such person is in the room.
   */
  String resolveOccupant(EntityRef room, String targetName)
  {
    if (targetName == null)
    {
      return null;
    }
    for (String name : currentOccupantNames(room.roomId()))
    {
      if (name.equalsIgnoreCase(targetName))
      {
        return name;
      }
    }
    return null;
  }

  /**
   * The names of persons currently in the room (overlay-aware): the snapshot occupants who have not moved
   * away, plus any materialised person who has moved in. Room membership, not the playing-set.
   */
  private List<String> currentOccupantNames(long roomId)
  {
    RoomSnapshot snapshot = roomSnapshot(roomId);
    if (snapshot == null)
    {
      return List.of();
    }
    List<String> result = new ArrayList<>();
    for (String name : snapshot.occupants())
    {
      Long current = roomOverlay.get(EntityRef.person(name));
      if (current == null || current == roomId) // snapshot occupant still here (or moved back within)
      {
        result.add(name);
      }
    }
    for (String name : personSnapshots.keySet()) // persons the run has touched...
    {
      if (snapshot.occupants().contains(name))
      {
        continue; // already considered above
      }
      Long current = roomOverlay.get(EntityRef.person(name));
      if (current != null && current == roomId) // ...who have moved into this room
      {
        result.add(name);
      }
    }
    return result;
  }

  Integer wornItem(EntityRef person, String position)
  {
    return requirePerson(person).worn().get(position);
  }

  Integer wieldedItem(EntityRef person, String position)
  {
    return requirePerson(person).wielded().get(position);
  }

  boolean itemExists(int id)
  {
    return !destroyedItems.contains(id) && itemSnapshot(id) != null;
  }

  private PersonSnapshot requirePerson(EntityRef person)
  {
    PersonSnapshot snapshot = personSnapshot(person.key());
    if (snapshot == null)
    {
      throw new IllegalStateException("sandbox: no snapshot for person " + person.key());
    }
    return snapshot;
  }

  private RoomSnapshot requireRoom(EntityRef room)
  {
    RoomSnapshot snapshot = roomSnapshot(room.roomId());
    if (snapshot == null)
    {
      throw new IllegalStateException("sandbox: no snapshot for room " + room.key());
    }
    return snapshot;
  }

  private ItemSnapshot requireItem(int itemId)
  {
    ItemSnapshot snapshot = itemSnapshot(itemId);
    if (snapshot == null)
    {
      throw new IllegalStateException("sandbox: no snapshot for item " + itemId);
    }
    return snapshot;
  }

  // =====================================================================================
  // The single write choke-point (Invariant 5)
  // =====================================================================================

  /**
   * Apply a production-permitted effect: mutate the overlay and append the journal entry, atomically. This
   * is the <b>only</b> method that writes the overlay or the journal. Callers pass only effects production
   * semantics allow (Invariant 10) — no operation is validated or rejected here.
   */
  public void applyEffect(SideEffect effect)
  {
    Map<String, Object> d = effect.detail();
    switch (effect.kind())
    {
      case MESSAGE_ROOM, MESSAGE_PERSON, MESSAGE_SELF, MESSAGE_ROOM_EXCL ->
      {
        // journal-only: messaging never mutates persistent state.
      }
      case SET_ATTRIBUTE ->
      {
        String name = (String) d.get("name");
        attrSet.computeIfAbsent(effect.target(), k -> new HashMap<>()).put(name, (String) d.get("value"));
        Set<String> removed = attrRemoved.get(effect.target());
        if (removed != null)
        {
          removed.remove(name);
        }
      }
      case REMOVE_ATTRIBUTE ->
      {
        String name = (String) d.get("name");
        attrRemoved.computeIfAbsent(effect.target(), k -> new HashSet<>()).add(name);
        Map<String, String> set = attrSet.get(effect.target());
        if (set != null)
        {
          set.remove(name);
        }
      }
      case MOVE -> roomOverlay.put(effect.target(), ((Number) d.get("destination")).longValue());
      case TRANSFER_MONEY ->
      {
        int amount = ((Number) d.get("amount")).intValue();
        EntityRef to = EntityRef.person((String) d.get("to"));
        moneyOverlay.put(effect.target(), moneyOf(effect.target()) - amount);
        moneyOverlay.put(to, moneyOf(to) + amount);
      }
      case CREATE_ITEM ->
      {
        int id = effect.target().itemId();
        itemContainer.put(id, null);
        itemContainerSeeded.add(id);
      }
      case ADD_ITEM ->
      {
        int id = ((Number) d.get("item")).intValue();
        itemContainer.put(id, effect.target());
        itemContainerSeeded.add(id);
      }
      case REMOVE_ITEM ->
      {
        int id = ((Number) d.get("item")).intValue();
        destroyedItems.add(id);
        itemContainer.remove(id);
      }
      case SET_ROOM_EXIT ->
      {
        String direction = (String) d.get("direction");
        Long destination = (Long) d.get("destination");
        exitOverlay.computeIfAbsent(effect.target(), k -> new HashMap<>()).put(direction, destination);
      }
      case SET_ROOM_DESCRIPTION -> descriptionOverlay.put(effect.target(), (String) d.get("description"));
      case SET_ROOM_PICTURE -> pictureOverlay.put(effect.target(), (String) d.get("picture"));
    }
    journal.add(effect);
  }

  /** The ordered side-effect journal produced so far (immutable view). */
  public List<SideEffect> journal()
  {
    return Collections.unmodifiableList(journal);
  }
}
