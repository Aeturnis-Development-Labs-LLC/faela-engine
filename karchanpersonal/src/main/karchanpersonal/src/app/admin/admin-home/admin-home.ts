import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ADMIN_ROUTE } from '../admin-routes';
import { ADMIN_NAV } from '../admin/admin-nav';

/**
 * The `/admin` landing. Previously `/admin` redirected straight to Characters, which made
 * Characters the accidental administration homepage. This is a small operational home that
 * groups the admin surface by what a deputy is doing (World / Behavior / Content / Operations
 * / Moderation, per the UX brief §5) rather than as one flat list of storage tables, and uses
 * the brief's product language (Behaviors, Scheduled Events, World State) while the underlying
 * routes and entity names stay unchanged. Counts and health ("842 rooms", "2 unhealthy") are a
 * later iteration once cheap count endpoints exist; this version is navigation only.
 */
@Component({
  selector: 'app-admin-home',
  imports: [RouterLink],
  templateUrl: './admin-home.html',
  styleUrl: './admin-home.css',
})
export class AdminHome {
  /** One-click create for the surface that already has an explicit create mode (Rooms). As
   *  other entities gain the workspace treatment, their quick actions join this list. */
  protected readonly newRoomRoute = ADMIN_ROUTE.rooms;

  /** Shared admin IA — the same groups the workspace shell's sidebar renders. */
  protected readonly groups = ADMIN_NAV;
}
