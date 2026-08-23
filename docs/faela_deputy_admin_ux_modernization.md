# Faela — Deputy/Admin UX Modernization

## From CRUD Panel to World-Building Workbench

> **Status:** Design note / UX architecture proposal  
> **Scope:** Deputy/admin interface in the unified `faela-app`  
> **Source basis:** Current Faela repository inspection of the live `main` branch
>
> **Core idea:**  
> The player interface is a Codex for experiencing Faela.  
> **The deputy interface should become a workbench for constructing Faela.**

---

# 1. Executive Summary

Faela's deputy/admin interface has good underlying capabilities, but it still presents most of them through an inherited CRUD-oriented interface.

The backend and frontend architecture are already in a strong position:

- the admin area is unified into `faela-app`;
- it is lazy-loaded;
- it is deputy-gated;
- ag-grid is loaded only when admin is entered;
- the player shell already provides Faela theming, errors, and toasts;
- most CRUD pages share a common `AdminComponent<T, U>` base;
- relation data is already fetched for several complex entities.

The main problem is therefore **not missing capability**.

It is that the UI exposes the storage/domain model almost one-for-one:

```text
choose database record
    ↓
edit database fields
    ↓
Update / Create / Delete / Cancel
    ↓
inspect another table
```

Faela would benefit from evolving this into:

```text
choose a world object or administrative task
    ↓
understand its context
    ↓
see related state and behavior
    ↓
make a safe, deliberate change
```

The goal is not a cosmetic reskin.

The goal is a **task-oriented deputy workstation**.

---

# 2. Current Admin Architecture

The admin area is mounted under:

```text
/admin/*
```

inside the unified player/deputy Angular app.

It is lazy-loaded behind deputy authorization, and the admin route chunk is also where ag-grid is registered. This means non-deputy players do not pay the cost of loading the admin feature set.

Current admin routes include:

```text
Characters
Rooms
Items
Areas
Guilds
Manpages
Methods
Commands
Events
Attributes
Worldattributes
Banishment
Boards
Blogs
Templates
Systemlog
```

The current `AdminShell` renders those features as one flat navigation strip.

Most feature screens use some variation of:

```text
┌────────────────────────┬────────────────────────┐
│ Edit selected object   │                        │
│                        │   ag-grid browser      │
│ field                  │                        │
│ field                  │                        │
│ field                  │                        │
│                        │                        │
│ Update Create Delete   │                        │
│ Cancel                 │                        │
└────────────────────────┴────────────────────────┘
```

This pattern is visible across Rooms, Methods, Commands, Events, Templates, Attributes, and other inherited admin surfaces.

---

# 3. Main UX Problem

The interface currently asks deputies to think like database maintainers.

Examples include:

- six room exits entered as numeric IDs;
- Method relationships entered as raw names;
- Room relationships entered as raw numbers;
- scheduled Events authored through raw month/day/hour/minute fields;
- script source edited in a plain textarea;
- Attributes edited as generic name/value/type database rows;
- Create and Update shown simultaneously;
- related information stacked vertically instead of organized around the selected entity.

That is functional, but it creates friction.

The future Faela admin UI should instead ask:

> **What is the deputy trying to accomplish?**

Examples:

```text
Edit this room
Attach behavior to this room
Inspect this item's history
Schedule this behavior
Find a character
Add state to this entity
Review script failures
```

The implementation can still use the same REST resources and JPA entities underneath.

---

# 4. Immediate Correctness Finding — M8 Route Residue

The repo inspection found a concrete navigation issue left behind by the M8 admin merge.

Admin features now live beneath:

```text
/admin/rooms
/admin/commands
/admin/methods
/admin/characters
...
```

However, some admin relation links still use pre-merge root routes such as:

```text
/rooms
/commands
/methods
/characters
```

Examples include:

- Commands linking to Methods and Rooms;
- Room relation grids linking to Commands and Characters;
- Guild relation grids linking to Characters;
- shared `LinkRenderer` prefixes supplied by several admin pages.

Because the root router no longer exposes those routes outside `/admin`, these links can navigate to nonexistent destinations.

## Recommended immediate action

Perform an **M8 admin-route residue sweep**.

Then centralize deputy entity routing so paths are not repeatedly hard-coded in individual grids and templates.

Possible shared routing map:

```text
AdminEntityRoute

ROOM       → /admin/rooms
CHARACTER  → /admin/characters
ITEM       → /admin/items
AREA       → /admin/areas
GUILD      → /admin/guilds
METHOD     → /admin/methods
COMMAND    → /admin/commands
EVENT      → /admin/events
```

A relation renderer should receive an entity type rather than a raw arbitrary route prefix.

---

# 5. Information Architecture

The current admin navigation is essentially a flat list of domain/storage concepts.

That should be grouped by deputy workflow.

Recommended conceptual structure:

```text
ADMINISTRATION

WORLD
  Rooms
  Areas
  Items
  Characters
  Guilds

BEHAVIOR
  Behaviors
  Commands
  Schedules
  State

CONTENT
  Templates
  Manpages
  Boards
  Blogs

OPERATIONS
  System Log

MODERATION
  Banishment
```

Initially:

```text
Behaviors → existing Methods
Schedules → existing Events

State
  Attributes
  World State → Worldattributes
```

Underlying entity names do not need to change immediately.

The UI can introduce clearer product language first.

---

# 6. Replace the Flat Admin Navbar with a Workspace Shell

The player UI is appropriately optimized for reading and play.

The admin UI has a different job.

A deputy-oriented desktop shell could be:

```text
┌────────────────────────────────────────────────────────────────┐
│ Administration                          Karn · Deputy     Help  │
├─────────────────┬──────────────────────────────────────────────┤
│ WORLD           │                                              │
│  Rooms          │                                              │
│  Areas          │                 WORKSPACE                    │
│  Items          │                                              │
│  Characters     │                                              │
│  Guilds         │                                              │
│                 │                                              │
│ BEHAVIOR        │                                              │
│  Behaviors      │                                              │
│  Commands       │                                              │
│  Schedules      │                                              │
│  State          │                                              │
│                 │                                              │
│ CONTENT         │                                              │
│ ...             │                                              │
└─────────────────┴──────────────────────────────────────────────┘
```

On smaller screens, the left navigation becomes a drawer.

The existing Faela design system is sufficient:

- Bootstrap 5.3;
- Faela light/dark tokens;
- display/UI/body type roles;
- existing focus and button treatments.

No second general-purpose UI framework is necessary.

---

# 7. Give `/admin` a Real Home

Currently `/admin` redirects directly to Characters.

That makes Characters the accidental administration homepage.

Instead, `/admin` should become a small operational dashboard.

Early version:

```text
Administration

WORLD
  Rooms
  Items
  Characters
  Guilds

BEHAVIOR
  Behaviors
  Commands
  Scheduled Events

QUICK ACTIONS
  + Room
  + Item
  + Behavior
  + Command

SYSTEM
  System Log
  World State
```

Later:

```text
Administration

WORLD
  842 rooms
  1,204 items
  147 characters

BEHAVIOR
  84 behaviors
  31 commands
  12 schedules
  2 unhealthy

ATTENTION
  2 script failures
  1 quarantined behavior
  3 repair actions available

RECENT
  Greyfen Crossing edited
  beacon-bell revision published
  Lantern Wardens updated
```

This can naturally become Faela's world-health dashboard.

---

# 8. Shared CRUD UX Layer

A major implementation advantage is the existing shared:

```text
AdminComponent<T, U>
```

It already centralizes common behavior including:

- list loading;
- selection;
- refresh;
- create;
- update;
- delete;
- cancel;
- toast reporting;
- ag-grid integration.

Rather than redesigning every feature independently, build a reusable deputy UX layer around this seam.

Potential components:

```text
AdminWorkspace
AdminPageHeader
AdminRecordBrowser
AdminActionBar
AdminEntityPicker
AdminSection
AdminEmptyState
AdminDangerAction
AdminStatusBadge
AdminBreadcrumbs
```

The exact component decomposition should be proven through a vertical slice rather than designed completely in advance.

---

# 9. Explicit Create and Edit Modes

A recurring current pattern is:

```text
Update
Create
Delete
Cancel
```

all visible simultaneously.

That forces the deputy to understand whether the form currently represents a new entity or an existing one.

Instead, make the state explicit.

## Existing entity

```text
Greyfen Crossing                      Room #481

[Save Changes]             [More ▾]
                            Delete…
```

## New entity

```text
New Room

[Create Room]              [Cancel]
```

Entry into create mode should be deliberate:

```text
+ New Room
```

This is a relatively small change with a large usability payoff.

---

# 10. Destructive Actions

Delete should not visually resemble Cancel.

Current destructive operations should move into an explicit danger flow:

```text
More
  Delete Room…
```

then:

```text
Delete Greyfen Crossing?

Room #481 will be permanently deleted.

[Cancel] [Delete Room]
```

Later, dependency-aware deletion can say:

```text
Cannot delete beacon-bell.

Used by:

Commands
  #31 — ring bell

Schedules
  #8 — Midnight Beacon

Triggers
  #42 — BELL_RUNG
```

This aligns directly with the scripting reliability roadmap.

---

# 11. Dirty-State Protection

The admin UI should distinguish:

```text
Saved
```

from:

```text
Unsaved changes
```

A shared dirty-state service or form guard should protect against accidental data loss when a deputy:

- selects another record;
- navigates to another admin page;
- uses browser Back;
- closes or reloads the page.

Possible behavior:

```text
Unsaved changes

You have changes to Greyfen Crossing that have not been saved.

[Stay] [Discard Changes]
```

This should be implemented once as a cross-admin pattern.

---

# 12. Selection Should Be URL State

Several admin routes already support direct entity URLs, such as:

```text
/admin/rooms/:id
/admin/methods/:name
/admin/commands/:id
/admin/characters/:name
```

However, grid selection often changes only in-memory state.

Instead, selecting an entity should navigate.

Example:

```text
/admin/rooms/481
```

Benefits:

- refresh-safe selected entity;
- browser Back/Forward;
- bookmarkable admin objects;
- shareable links between deputies;
- cleaner breadcrumbs;
- reliable relation links.

The URL should describe the deputy's current workspace state.

---

# 13. Room Workspace — Recommended First Vertical Slice

Rooms are the best proof-of-concept because the current Room page already gathers a rich set of related information.

Selecting a Room currently loads:

- the Room itself;
- Characters in the Room;
- Items in the Room;
- Room Attributes;
- room-bound Commands.

The backend work for a contextual workspace is therefore largely already available.

## Proposed Room workspace

```text
Greyfen Crossing                              Room #481
Area: Greyfen                                 Owner: Karn

[Overview] [Connections] [Contents] [Behavior] [State]

────────────────────────────────────────────────────
```

### Overview

```text
Title
[ Greyfen Crossing                              ]

Description
[                                                   ]
[                                                   ]

Picture
[ ...                                               ]

                                      [Save Changes]
```

### Connections

```text
North     Old North Road        #480   [Open]
South     Greyfen Verge         #482   [Open]
East      —
West      Marsh Track           #490   [Open]
Up        —
Down      —
```

This is preferable to six bare numeric ID fields.

### Contents

```text
CHARACTERS                    ITEMS

Elowen                        Brass Bell
Warden Tel                    Old Chest
                              Lantern

[Add Character]               [Add Item]
```

### Behavior

```text
COMMANDS

ring bell
examine beacon
open chest

+ Attach Command

TRIGGERS                       ← later

PERSON_ENTERED_ROOM
BELL_RUNG
```

### State

```text
ATTRIBUTES

faela.beacon_lit        true
quest.greyfen.state     opened

+ Attribute
```

This demonstrates the larger design principle:

> **A deputy should interact with a world object in context, not reconstruct that object's meaning across several unrelated CRUD screens.**

---

# 14. Entity Pickers Instead of Raw Foreign Keys

A recurring inherited pattern exposes relationships as raw IDs or names.

Examples:

```text
Room exit → numeric Room ID
Command   → raw Method name
Command   → numeric Room ID
Event     → raw Method name
Event     → numeric Room ID
```

These should become reusable entity pickers.

## Behavior picker

```text
Behavior

[ beacon-bell                         ▾ ]

beacon-bell
first-beacon-arrival
greyfen-listen
warden-dialogue
```

## Room picker

```text
Room

[ Search rooms...                        ]

#481  Old North Beacon · Greyfen
#482  Greyfen Verge · Greyfen
```

IDs should still be visible.

Deputies should not need to memorize them.

---

# 15. Scheduled Event UX

The current scheduled Event editor exposes its storage representation directly:

```text
Month
Day of month
Hour
Minute
Day of week
Methodname
Room
```

This should be wrapped in a human scheduling interface.

Example:

```text
Schedule

Runs
[ Every day ▾ ]

At
[ 00 ] : [ 00 ]
```

Advanced form:

```text
Month        [ Any       ▾ ]
Day          [ Any       ▾ ]
Weekday      [ Any       ▾ ]
Hour         [ 00        ▾ ]
Minute       [ 00        ▾ ]

Next matching runs:
  Tomorrow, 00:00
  Wednesday, 00:00
  Thursday, 00:00
```

The backend schema does not need to change for this.

This is simply a human interface over the existing scheduling fields.

Long term, current `Event` should conceptually become:

```text
Scheduled Event
Schedule Binding
```

to distinguish it from semantic Domain Events.

---

# 16. Methods Should Become Behavior Workspaces

The current Method authoring screen is essentially:

```text
Name
Owner
Source textarea
Commands grid
```

That is too weak for behavior capable of changing an authoritative persistent world.

The future Behavior workspace should converge with the scripting architecture roadmap.

Example:

```text
BEACON-BELL

Published · Revision 7 · Healthy

[Edit Draft] [Test] [Disable]

SOURCE
────────────────────────────────────

function execute(ctx) {
    ...
}

────────────────────────────────────

USED BY

Commands
  ring bell             North Beacon

Schedules
  midnight-beacon       North Beacon

Triggers
  BELL_RUNG             North Beacon

CAPABILITIES

SEND_ROOM_MESSAGE
WRITE_ROOM_STATE

RECENT EXECUTIONS

23:14   Success
22:03   Success
```

This naturally supports later:

- validation;
- revisions;
- draft/publish lifecycle;
- testing;
- dependency visibility;
- capability declaration;
- runtime health;
- quarantine.

The admin UX and scripting architecture should therefore not be planned independently.

---

# 17. Templates — Separate Editing from History

Template administration already contains useful functionality:

- source editing;
- history retrieval;
- revision grid;
- current/previous comparison;
- unified diff.

The problem is mostly composition.

Instead of stacking everything together:

```text
Editor
Buttons
History Grid
Comparison Controls
Diff
```

use workspace tabs:

```text
[Edit] [History]
```

## Edit

```text
Name
Comment
Contents

[Save]
```

## History

```text
Revision list

Selected comparison

Unified diff
```

This is an example where the required capability already exists and needs only better information architecture.

---

# 18. Attribute / State Inspector

Attributes are currently edited through generic CRUD fields:

```text
Id
Name
Value
Type
```

This will become increasingly awkward as Faela adopts typed and namespaced state.

Recommended direction:

```text
STATE

Name                         Type       Value
────────────────────────────────────────────────
faela.beacon_seen            boolean    true
quest.old_beacon.state       string     opened
faela.death_count            integer    7

                                         + Add
```

Selecting a row opens a small inline editor or side panel.

Later this can enforce:

- type-specific controls;
- namespace rules;
- reserved `system.*`;
- null-safe defaults;
- world/person/room/item state distinctions.

This makes the admin interface a real state inspector rather than a generic attribute table.

---

# 19. Deputy Identity

The current shell renders a full-width current-administrator alert containing:

- administrator name;
- title;
- email;
- creation date;
- valid-until date.

This information is useful, but too visually prominent.

Move it into the admin header:

```text
Administration                       Karn · Deputy ▾
```

Expanded account panel:

```text
Karn
Senior Deputy

email@example.com
Access valid until ...
```

This preserves the information while reducing persistent visual noise.

---

# 20. Error and Validation UX

The application already has:

- shared REST error handling;
- global error collection;
- expandable error alerts;
- success toasts.

These are useful for unexpected system-level failures.

But validation should become local.

Instead of:

```text
HTTP 400 Bad Request
```

after submission, use:

```text
Command Pattern

[ ([a-z+                                 ]

Invalid regular expression:
Unclosed character class.
```

Similarly:

```text
Behavior Source

Line 18, column 7:
Unexpected token ...
```

The rule should become:

> **Authoring mistakes should be explained at the place where they were authored.**

Global alerts remain for unexpected failures.

---

# 21. Existing Technology Is Sufficient

The current admin app already has the necessary general UI foundation:

- Angular 21;
- Angular signal forms;
- Bootstrap 5.3;
- ng-bootstrap;
- ag-grid;
- `ngx-diff`;
- Faela light/dark theme tokens;
- common toasts and errors.

Do not introduce another general UI framework merely for the admin redesign.

A specialized source-code editor for Behavior authoring can be evaluated separately during the scripting authoring milestone.

---

# 22. Recommended Delivery Slices

The admin redesign should be incremental.

## A0 — Admin Correctness

**Goal:** remove concrete bugs and obvious friction.

Work:

1. M8 admin-route residue sweep;
2. centralize admin entity route generation;
3. explicit Create vs Edit mode;
4. Delete confirmation;
5. URL-backed entity selection;
6. relation-link regression tests.

## A1 — Deputy Workspace

**Goal:** fix global information architecture.

Work:

1. grouped sidebar/drawer;
2. actual `/admin` dashboard;
3. compact deputy identity;
4. breadcrumbs;
5. context-sensitive Help;
6. responsive mobile navigation.

## A2 — CRUD UX Kit

**Goal:** establish reusable admin primitives.

Work:

1. shared page header;
2. shared action bar;
3. dirty-state tracking;
4. unsaved-change navigation guard;
5. entity picker;
6. standard empty/loading/error states;
7. standard destructive action flow;
8. reusable relationship lists.

## A3 — World Workspace

**Goal:** make world authoring pleasant.

Migration order:

1. Rooms;
2. Items;
3. Characters;
4. Areas;
5. Guilds.

Rooms should prove the model first.

## A4 — Behavior Studio

**Goal:** merge admin UX with the scripting architecture roadmap.

Work:

1. Methods presented as Behaviors;
2. better source editor;
3. JavaScript validation;
4. command-pattern validation;
5. dependency graph;
6. Test workflow;
7. draft/publish lifecycle;
8. revisions;
9. capabilities;
10. runtime health and quarantine;
11. improved Schedule authoring.

## A5 — Operations

**Goal:** make Faela maintainable as a live world.

Potential work:

```text
Script Health
Execution Diagnostics
System Log
World State
Reconciliation / Repair
Moderation
World Memory diagnostics
```

This should grow from actual operational needs rather than become a generic control center prematurely.

---

# 23. Recommended First Proof

The first serious redesign should be **Rooms**.

Why Rooms?

Because the current page already combines:

- editable identity;
- area;
- description;
- image;
- six spatial connections;
- contained Characters;
- contained Items;
- Attributes;
- Commands;
- all-Room browsing.

That means Rooms can validate nearly every important admin UX concept:

- record browser;
- URL-backed selection;
- workspace header;
- tabbed/contextual organization;
- entity picker;
- relation navigation;
- save state;
- destructive actions;
- nested state;
- related behavior.

If Rooms becomes dramatically easier to understand without changing its backend APIs, the workspace pattern has proven itself.

---

# 24. Design Principles

## Task orientation

> Organize the interface around what deputies are doing, not around database tables.

## Context

> Related world information should be visible from the entity it belongs to.

## Safe mutation

> Create, edit, publish, disable, and delete should be explicit states and actions.

## Navigability

> Every important world/admin object should have a stable URL.

## Relationship visibility

> Related entities should be discoverable and clickable.

## Reuse

> Shared CRUD and workspace behavior should be implemented once.

## Progressive sophistication

> Simple world editing should remain simple; advanced scripting/operations tools should appear only where relevant.

## Visual distinction

> The admin surface should share Faela's visual language without pretending that world administration is a parchment book.

## Authority

> UX improvements must not weaken backend authorization or Java authority.

---

# 25. Long-Horizon Product Identity

The player interface and deputy interface should be related, but not identical.

## Player surface

```text
reading
playing
writing
remembering
```

It should feel like:

> **experiencing Faela through a Codex.**

## Deputy surface

```text
constructing
connecting
authoring
testing
repairing
observing
```

It should feel like:

> **working on the machinery of the world.**

This distinction gives the deputy UI its own coherent purpose.

---

# 26. Final Thesis

The current Faela admin panel is not fundamentally broken.

It is **under-composed**.

The repo already contains:

- rich world entities;
- related-data APIs;
- shared CRUD infrastructure;
- grids;
- history/diff tools;
- Faela theming;
- unified authorization;
- a lazy-loaded deputy boundary.

The next step is to stop exposing those capabilities as isolated database forms and begin composing them into coherent workspaces.

The transformation is:

```text
Inherited admin panel:

database table
    +
database form
    +
another database table
```

into:

```text
Faela deputy workbench:

world object
    ↓
context
    ↓
relationships
    ↓
state
    ↓
behavior
    ↓
safe authoring
```

The strongest near-term path is:

> **Fix admin correctness first, establish the workspace shell, then prove the design through Rooms before expanding it to the rest of the world-authoring surface.**

And the long-horizon identity is simple:

> **Players use Faela's interface to inhabit the world. Deputies use it to build the world.**
