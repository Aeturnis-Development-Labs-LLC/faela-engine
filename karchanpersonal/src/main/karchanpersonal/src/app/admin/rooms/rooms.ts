import {Component, inject, OnInit, signal, viewChild} from '@angular/core';
import { ADMIN_ROUTE } from '../admin-routes';
import {WorkspaceComponent} from '../admin/workspace.component';
import {ToastService} from '../../toast.service';
import {RoomsRestService} from '../rooms-rest.service';
import {ItemSub} from '../item-sub/item-sub';
import {AttributesSub} from '../attributes-sub/attributes-sub';
import {AgGridAngular} from 'ag-grid-angular';
import {form, FormField} from '@angular/forms/signals';
import {Room} from './room.model';
import {rowSelection} from '../aggrid.utils';
import {ColDef} from 'ag-grid-community';
import {Command} from '../commands/command.model';
import {AdminMudType} from '../adminmudtype';
import {LinkRenderer} from '../link-renderer/link-renderer';
import {MudCharacter} from '../characters/character.model';

export interface RoomData {
  id: number | null;
  title: string;
  picture: string;
  contents: string;
  north: number | null;
  south: number | null;
  west: number | null;
  east: number | null;
  up: number | null;
  down: number | null;
  owner: string;
  area: string;
}

@Component({
  selector: 'app-rooms',
  imports: [AgGridAngular, FormField, ItemSub, AttributesSub],
  templateUrl: './rooms.html',
  styleUrls: ['./rooms.css', '../admin/admin-workspace.css'],
})
export class Rooms extends WorkspaceComponent<Room, number> implements OnInit {
  override restService = inject(RoomsRestService);
  override toastService = inject(ToastService);
  protected override readonly entityRoute = ADMIN_ROUTE.rooms;
  protected override idFromParam(raw: string): number | null {
    const n = Number(raw);
    return isNaN(n) ? null : n;
  }

  itemSub = viewChild.required(ItemSub);
  attributesSub = viewChild.required(AttributesSub);

  // Column Definitions: Defines & controls grid columns.
  override colDefs: ColDef[] = [
    {field: "id", filter: true, width: 150},
    {field: "title", filter: true, width: 100},
    {field: "area", filter: true, width: 100},
    {field: "owner", filter: true, width: 100},
  ];

  colDefsCommands: ColDef[] = [
    {field: "id", filter: true, width: 150, cellRenderer: LinkRenderer, cellRendererParams: {prefix: ADMIN_ROUTE.commands}},
    {field: "command", filter: true, width: 100},
  ];

  colDefsCharacters: ColDef[] = [
    {field: "name", filter: true, width: 150, cellRenderer: LinkRenderer, cellRendererParams: {prefix: ADMIN_ROUTE.characters}},
    {field: "room", filter: true, width: 100},
    {field: "race", width: 100},
    {field: "sex", width: 100},
    {field: "address", filter: true},
    {field: "owner", filter: true, width: 100},
    {field: "creation"},
  ];

  commands = signal<Command[]>([]);
  characters = signal<MudCharacter[]>([]);

  roomModel = signal<RoomData>({
    id: null,
    title: "",
    picture: "",
    contents: "",
    north: null,
    south: null,
    west: null,
    east: null,
    up: null,
    down: null,
    owner: "",
    area: "",
  })

  form = form(this.roomModel);

  ngOnInit() {
    this.watchRoute();
  }

  /** Title of a neighbouring room, resolved from the already-loaded browser rows — no extra
   *  fetch and no new endpoint (keeping the backend APIs unchanged is part of the proof). */
  protected neighbourTitle(id: number | null | undefined): string | null {
    if (id === undefined || id === null) {
      return null;
    }
    const match = this.rowData.find(r => r !== null && (r as Room).id === id);
    return match ? (match as Room).title ?? null : null;
  }

  override setItemById(id: number | undefined | null) {
    if (id === undefined || id === null) {
      return false;
    }
    this.restService.get(id).subscribe({
      next: (data) => {
        if (data !== undefined) {
          this.item.set(data);
          this.setForm();
          this.mode.set('edit');
        }
      }
    });
    this.restService.getCommands(id).subscribe({
      next: (data) => {
        if (data !== undefined) {
          this.commands.set(data);
        }
      }
    });
    this.restService.getCharacters(id).subscribe({
      next: (data) => {
        if (data !== undefined) {
          this.characters.set(data);
        }
      }
    });
    this.itemSub().getItemsOfRoom(id);
    this.attributesSub().getAttributesOfRoom(id);
    return false;
  }

  override setForm() {
    const room = this.item();
    this.roomModel.set({
      id: room.id ?? null,
      title: room.title ?? "",
      picture: room.picture ?? "",
      contents: room.contents ?? "",
      north: room.north ?? null,
      south: room.south ?? null,
      west: room.west ?? null,
      east: room.east ?? null,
      up: room.up ?? null,
      down: room.down ?? null,
      owner: room.owner ?? "",
      area: room.area ?? "",
    })
  }

  override getForm(): Room {
    const room = this.item();
    const formModel = this.roomModel();
    room.area = formModel.area == "" ? null : formModel.area;
    room.contents = formModel.contents == "" ? null : formModel.contents;
    room.down = formModel.down;
    room.east = formModel.east;
    room.id = formModel.id;
    room.north = formModel.north;
    room.owner = formModel.owner == "" ? null : formModel.owner;
    room.picture = formModel.picture == "" ? null : formModel.picture;
    room.south = formModel.south;
    room.title = formModel.title == "" ? null : formModel.title;
    room.up = formModel.up;
    room.west = formModel.west;
    return room;
  }

  override makeItem(): Room {
    return new Room();
  }

  protected readonly rowSelection = rowSelection;
  protected readonly AdminMudType = AdminMudType;
}
