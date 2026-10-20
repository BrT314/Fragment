export interface Tag {
  id: string;
  name: string;
  createdAt: number;
}

export interface Note {
  id: number;
  title: string;
  content: string;
  updatedAt: number;
  isPinned: boolean;
  orderIndex: number;
  tagIds?: string[];
}

export interface ReminderOccurrence {
  id: string;
  timestamp: number;
}

export interface Task {
  id: number;
  title: string;
  isCompleted: boolean;
  dueDate?: string | null;
  dueTimestamp?: number | null;
  reminderEnabled: boolean;
  reminderTimestamp?: number | null;
  occurrences: ReminderOccurrence[];
  notes?: string | null;
  createdAt: number;
  completedAt?: number | null;
  orderIndex: number;
}

export type ScreenTab = 'notes' | 'data' | 'tasks';

export interface ReminderHealth {
  notificationsEnabled: boolean;
  channelBlocked: boolean;
  exactAlarmsAllowed: boolean;
  batteryRestricted: boolean;
  batteryOptimizationSupported: boolean;
  batteryOptimizationIgnored: boolean;
  tracksSystemAlarms: boolean;
  systemAlarmArmedAt: number | null;
  needsAttention: boolean;
}
