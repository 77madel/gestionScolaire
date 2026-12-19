import type { Module } from '@core';

// Sidebar route metadata
export interface RouteInfo {
  path: string;
  title: string;
  iconType: string;
  icon: string;
  class: string;
  groupTitle: boolean;
  badge: string;
  badgeClass: string;
  submenu: RouteInfo[];
  /** Entrée affichée seulement si l'un de ces modules est actif pour le profil (ex. examens). */
  modules?: Module[];
}
