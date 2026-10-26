import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { Note, Task, ReminderOccurrence, ScreenTab, ReminderHealth, Tag } from '../types';

interface FragmentsContextType {
  notes: Note[];
  tasks: Task[];
  tags: Tag[];
  currentTab: ScreenTab;
  setTab: (tab: ScreenTab) => void;
  noteEditorState: { isOpen: boolean; note: Note | null; initialTagIds?: string[] };
  taskEditorState: { isOpen: boolean; task: Task | null };
  openCreateNote: (initialTagIds?: string[]) => void;
  openEditNote: (note: Note) => void;
  closeNoteEditor: () => void;
  saveNote: (title: string, content: string, isPinned: boolean, tagIds?: string[]) => void;
  autoSaveNote: (title: string, content: string, isPinned: boolean, tagIds?: string[]) => void;
  deleteNote: (note: Note) => void;
  toggleNotePin: (note: Note) => void;
  reorderNotes: (orderedNotes: Note[]) => void;
  createTag: (name: string) => Tag;
  deleteTag: (tagId: string) => void;
  openCreateTask: () => void;
  openEditTask: (task: Task) => void;
  openTaskById: (taskId: number) => void;
  closeTaskEditor: () => void;
  saveTask: (
    title: string,
    dueTimestamp?: number | null,
    reminderEnabled?: boolean,
    occurrences?: ReminderOccurrence[],
    notes?: string | null
  ) => void;
  deleteTask: (task: Task) => void;
  toggleTaskComplete: (task: Task) => void;
  reorderTasks: (orderedTasks: Task[]) => void;
  reminderHealth: ReminderHealth;
  refreshReminderHealth: () => void;
  requestNotificationPermission: () => Promise<void>;
  nextReminderAt: number | null;
  activeAlertTask: Task | null;
  dismissActiveAlert: () => void;
}

const STORAGE_KEY_NOTES = 'fragments_notes_v1';
const STORAGE_KEY_TASKS = 'fragments_tasks_v1';
const STORAGE_KEY_TAGS = 'fragments_tags_v1';
const STORAGE_KEY_SEEDED = 'fragments_seeded_v1';

const FragmentsContext = createContext<FragmentsContextType | null>(null);

export const FragmentsProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [currentTab, setCurrentTab] = useState<ScreenTab>('notes');
  const [tags, setTags] = useState<Tag[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY_TAGS);
      if (saved) {
        const parsed = JSON.parse(saved);
        if (Array.isArray(parsed) && parsed.length > 0) return parsed;
      }
    } catch {
      // ignore
    }
    return [
      { id: 'tag_sffv', name: 'sffv', createdAt: Date.now() - 7200000 },
      { id: 'tag_movie', name: 'movie', createdAt: Date.now() - 3600000 }
    ];
  });

  const [notes, setNotes] = useState<Note[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY_NOTES);
      if (saved) {
        const parsed: Note[] = JSON.parse(saved);
        if (Array.isArray(parsed) && parsed.length > 0) {
          const hasAnyTags = parsed.some(n => n.tagIds && n.tagIds.length > 0);
          if (!hasAnyTags) {
            return parsed.map((n, idx) => {
              if (idx === 0) return { ...n, tagIds: ['tag_sffv'] };
              if (idx === 1) return { ...n, tagIds: ['tag_movie'] };
              return n;
            });
          }
          return parsed;
        }
      }
    } catch {
      // ignore
    }
    return [];
  });

  const [tasks, setTasks] = useState<Task[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY_TASKS);
      if (saved) return JSON.parse(saved);
    } catch {
      // ignore
    }
    return [];
  });

  const [noteEditorState, setNoteEditorState] = useState<{
    isOpen: boolean;
    note: Note | null;
    initialTagIds?: string[];
  }>({
    isOpen: false,
    note: null,
    initialTagIds: []
  });

  const [taskEditorState, setTaskEditorState] = useState<{ isOpen: boolean; task: Task | null }>({
    isOpen: false,
    task: null
  });

  const [activeAlertTask, setActiveAlertTask] = useState<Task | null>(null);

  // Play sound for reminders
  const playReminderChime = useCallback(() => {
    try {
      const ctx = new (window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext)();
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(587.33, ctx.currentTime); // D5
      osc.frequency.exponentialRampToValueAtTime(880, ctx.currentTime + 0.15); // A5
      gain.gain.setValueAtTime(0.3, ctx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.01, ctx.currentTime + 0.4);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start();
      osc.stop(ctx.currentTime + 0.45);
    } catch {
      // audio context may require user interaction
    }
  }, []);

  // Compute Reminder Health
  const [reminderHealth, setReminderHealth] = useState<ReminderHealth>(() => {
    const hasNotificationApi = typeof window !== 'undefined' && 'Notification' in window;
    const permission = hasNotificationApi ? Notification.permission : 'denied';
    const notificationsEnabled = permission === 'granted';
    return {
      notificationsEnabled,
      channelBlocked: false,
      exactAlarmsAllowed: true,
      batteryRestricted: false,
      batteryOptimizationSupported: false,
      batteryOptimizationIgnored: true,
      tracksSystemAlarms: true,
      systemAlarmArmedAt: null,
      needsAttention: !notificationsEnabled
    };
  });

  const refreshReminderHealth = useCallback(() => {
    const hasNotificationApi = typeof window !== 'undefined' && 'Notification' in window;
    const permission = hasNotificationApi ? Notification.permission : 'denied';
    const notificationsEnabled = permission === 'granted';

    setReminderHealth(prev => ({
      ...prev,
      notificationsEnabled,
      needsAttention: !notificationsEnabled
    }));
  }, []);

  const requestNotificationPermission = useCallback(async () => {
    if (typeof window !== 'undefined' && 'Notification' in window) {
      try {
        const result = await Notification.requestPermission();
        refreshReminderHealth();
        if (result === 'granted') {
          new Notification('Fragment Reminders Enabled', {
            body: 'You will receive reminders for scheduled tasks.',
            icon: '/app-icon.svg'
          });
        }
      } catch {
        // ignore
      }
    }
  }, [refreshReminderHealth]);

  // Initial Data Seeding identical to Android FragmentsViewModel
  useEffect(() => {
    const isSeeded = localStorage.getItem(STORAGE_KEY_SEEDED);
    if (!isSeeded && notes.length === 0 && tasks.length === 0) {
      const now = Date.now();
      const initialTags: Tag[] = [
        { id: 'tag_sffv', name: 'sffv', createdAt: now - 7200000 },
        { id: 'tag_movie', name: 'movie', createdAt: now - 3600000 }
      ];

      const initialNotes: Note[] = [
        {
          id: 1,
          title: 'What is Fragments',
          content: 'A quiet personal space for small fragments of thoughts, everyday ideas, and simple unfinished things.',
          updatedAt: now,
          isPinned: true,
          orderIndex: 0,
          tagIds: ['tag_sffv']
        },
        {
          id: 2,
          title: 'Quiet Workspace',
          content: 'A digital notebook that lets you capture thoughts quickly without productivity noise.',
          updatedAt: now - 3600000,
          isPinned: false,
          orderIndex: 1,
          tagIds: ['tag_sffv']
        },
        {
          id: 3,
          title: 'Favorite Films & Sci-Fi',
          content: 'Solaris, Blade Runner 2049, Arrival, Interstellar, Dune Part Two.',
          updatedAt: now - 1800000,
          isPinned: false,
          orderIndex: 2,
          tagIds: ['tag_movie']
        }
      ];

      const initialTasks: Task[] = [
        {
          id: 1,
          title: 'Capture first quick thought',
          isCompleted: false,
          dueDate: 'Today',
          dueTimestamp: now + 3600000 * 2,
          reminderEnabled: true,
          reminderTimestamp: now + 3600000 * 2,
          occurrences: [],
          createdAt: now - 1800000,
          orderIndex: 0
        },
        {
          id: 2,
          title: 'Organize weekend reading',
          isCompleted: false,
          dueDate: null,
          dueTimestamp: null,
          reminderEnabled: false,
          reminderTimestamp: null,
          occurrences: [],
          createdAt: now - 3600000,
          orderIndex: 1
        },
        {
          id: 3,
          title: 'Create personal workspace',
          isCompleted: true,
          dueDate: 'Yesterday',
          dueTimestamp: null,
          reminderEnabled: false,
          reminderTimestamp: null,
          occurrences: [],
          createdAt: now - 86400000,
          completedAt: now - 7200000,
          orderIndex: 2
        }
      ];

      setNotes(initialNotes);
      setTasks(initialTasks);
      localStorage.setItem(STORAGE_KEY_NOTES, JSON.stringify(initialNotes));
      localStorage.setItem(STORAGE_KEY_TASKS, JSON.stringify(initialTasks));
      localStorage.setItem(STORAGE_KEY_SEEDED, 'true');
    }
  }, [notes.length, tasks.length]);

  // Save notes to storage on change
  useEffect(() => {
    localStorage.setItem(STORAGE_KEY_NOTES, JSON.stringify(notes));
  }, [notes]);

  // Save tasks to storage on change
  useEffect(() => {
    localStorage.setItem(STORAGE_KEY_TASKS, JSON.stringify(tasks));
  }, [tasks]);

  // Save tags to storage on change
  useEffect(() => {
    localStorage.setItem(STORAGE_KEY_TAGS, JSON.stringify(tags));
  }, [tags]);

  // Compute nextReminderAt
  const nextReminderAt = React.useMemo(() => {
    const now = Date.now();
    let earliest: number | null = null;
    for (const task of tasks) {
      if (!task.reminderEnabled || task.isCompleted) continue;
      const candidates: number[] = [];
      if (task.dueTimestamp && task.dueTimestamp > now) {
        candidates.push(task.dueTimestamp);
      }
      for (const occ of task.occurrences) {
        if (occ.timestamp > now) {
          candidates.push(occ.timestamp);
        }
      }
      for (const cand of candidates) {
        if (earliest === null || cand < earliest) {
          earliest = cand;
        }
      }
    }
    return earliest;
  }, [tasks]);

  // Background Watcher for Reminders
  useEffect(() => {
    const triggeredSet = new Set<string>();

    const checkReminders = () => {
      const now = Date.now();
      tasks.forEach(task => {
        if (!task.reminderEnabled || task.isCompleted) return;

        const checkTimestamp = (ts: number, idSuffix: string) => {
          // Trigger within a 60 second window
          if (ts <= now && now - ts < 60000) {
            const key = `${task.id}_${idSuffix}_${Math.floor(ts / 60000)}`;
            if (!triggeredSet.has(key)) {
              triggeredSet.add(key);
              playReminderChime();
              setActiveAlertTask(task);

              if (typeof window !== 'undefined' && 'Notification' in window && Notification.permission === 'granted') {
                new Notification(`Reminder: ${task.title}`, {
                  body: task.notes || 'Scheduled task is due now.',
                  icon: '/fragments_icon.jpg'
                });
              }
            }
          }
        };

        if (task.dueTimestamp) {
          checkTimestamp(task.dueTimestamp, 'due');
        }
        task.occurrences.forEach(occ => {
          checkTimestamp(occ.timestamp, occ.id);
        });
      });
    };

    const interval = setInterval(checkReminders, 5000);
    return () => clearInterval(interval);
  }, [tasks, playReminderChime]);

  // Note actions
  const openCreateNote = useCallback((initialTagIds?: string[]) => {
    setNoteEditorState({ isOpen: true, note: null, initialTagIds: initialTagIds || [] });
  }, []);

  const openEditNote = useCallback((note: Note) => {
    setNoteEditorState({ isOpen: true, note });
  }, []);

  const closeNoteEditor = useCallback(() => {
    setNoteEditorState({ isOpen: false, note: null });
  }, []);

  const createTag = useCallback((name: string): Tag => {
    const trimmed = name.trim();
    const existing = tags.find(t => t.name.trim().toLowerCase() === trimmed.toLowerCase());
    if (existing) {
      return existing;
    }
    const newTag: Tag = {
      id: `tag_${Date.now()}_${Math.random().toString(36).substring(2, 6)}`,
      name: trimmed,
      createdAt: Date.now()
    };
    setTags(prev => [...prev, newTag]);
    return newTag;
  }, [tags]);

  const deleteTag = useCallback((tagId: string) => {
    setTags(prev => prev.filter(t => t.id !== tagId));
    setNotes(prevNotes =>
      prevNotes.map(n =>
        n.tagIds && n.tagIds.includes(tagId)
          ? { ...n, tagIds: n.tagIds.filter(id => id !== tagId) }
          : n
      )
    );
  }, []);

  const saveNote = useCallback((
    title: string,
    content: string,
    isPinned: boolean,
    tagIds?: string[]
  ) => {
    const currentNote = noteEditorState.note;
    const trimmedTitle = title.trim();
    const trimmedContent = content.trim();

    if (!trimmedTitle && !trimmedContent) {
      closeNoteEditor();
      return;
    }

    const finalTitle = trimmedTitle;
    const finalTagIds = tagIds !== undefined ? tagIds : (currentNote?.tagIds || []);

    setNotes(prevNotes => {
      if (!currentNote) {
        // Create new
        const newNote: Note = {
          id: Date.now(),
          title: finalTitle,
          content: trimmedContent,
          updatedAt: Date.now(),
          isPinned,
          orderIndex: 0,
          tagIds: finalTagIds
        };

        const pinned = prevNotes.filter(n => n.isPinned);
        const unpinned = prevNotes.filter(n => !n.isPinned);

        if (isPinned) {
          const updatedOthers = pinned.map((n, i) => ({ ...n, orderIndex: i + 1 }));
          return [newNote, ...updatedOthers, ...unpinned];
        } else {
          const updatedOthers = unpinned.map((n, i) => ({ ...n, orderIndex: i + 1 }));
          return [...pinned, newNote, ...updatedOthers];
        }
      } else {
        // Update existing
        if (currentNote.isPinned !== isPinned) {
          const otherNotes = prevNotes.filter(n => n.id !== currentNote.id);
          const currentPinned = otherNotes.filter(n => n.isPinned);
          const currentUnpinned = otherNotes.filter(n => !n.isPinned);

          const updatedCurrent: Note = {
            ...currentNote,
            title: finalTitle,
            content: trimmedContent,
            updatedAt: Date.now(),
            isPinned,
            orderIndex: 0,
            tagIds: finalTagIds
          };

          if (isPinned) {
            return [updatedCurrent, ...currentPinned, ...currentUnpinned];
          } else {
            return [...currentPinned, updatedCurrent, ...currentUnpinned];
          }
        } else {
          return prevNotes.map(n =>
            n.id === currentNote.id
              ? {
                  ...n,
                  title: finalTitle,
                  content: trimmedContent,
                  updatedAt: Date.now(),
                  isPinned,
                  tagIds: finalTagIds
                }
              : n
          );
        }
      }
    });

    closeNoteEditor();
  }, [noteEditorState.note, closeNoteEditor]);

  const autoSaveNote = useCallback((
    title: string,
    content: string,
    isPinned: boolean,
    tagIds?: string[]
  ) => {
    const currentNote = noteEditorState.note;
    const trimmedTitle = title.trim();
    const trimmedContent = content.trim();

    if (!trimmedTitle && !trimmedContent) {
      return;
    }

    const finalTitle = trimmedTitle;
    const finalTagIds = tagIds !== undefined ? tagIds : (currentNote?.tagIds || []);
    const now = Date.now();

    if (!currentNote) {
      const newNote: Note = {
        id: now,
        title: finalTitle,
        content: trimmedContent,
        updatedAt: now,
        isPinned,
        orderIndex: 0,
        tagIds: finalTagIds
      };

      setNotes(prevNotes => {
        const pinned = prevNotes.filter(n => n.isPinned);
        const unpinned = prevNotes.filter(n => !n.isPinned);
        if (isPinned) {
          const updatedOthers = pinned.map((n, i) => ({ ...n, orderIndex: i + 1 }));
          return [newNote, ...updatedOthers, ...unpinned];
        } else {
          const updatedOthers = unpinned.map((n, i) => ({ ...n, orderIndex: i + 1 }));
          return [...pinned, newNote, ...updatedOthers];
        }
      });

      setNoteEditorState(prev => ({
        ...prev,
        note: newNote,
        initialTagIds: finalTagIds
      }));
    } else {
      if (
        currentNote.title === finalTitle &&
        currentNote.content === trimmedContent &&
        currentNote.isPinned === isPinned &&
        JSON.stringify(currentNote.tagIds || []) === JSON.stringify(finalTagIds)
      ) {
        return;
      }

      const updatedCurrent: Note = {
        ...currentNote,
        title: finalTitle,
        content: trimmedContent,
        updatedAt: now,
        isPinned,
        tagIds: finalTagIds
      };

      setNotes(prevNotes =>
        prevNotes.map(n => (n.id === currentNote.id ? updatedCurrent : n))
      );

      setNoteEditorState(prev => ({
        ...prev,
        note: updatedCurrent,
        initialTagIds: finalTagIds
      }));
    }
  }, [noteEditorState.note]);

  const deleteNote = useCallback((note: Note) => {
    setNotes(prev => prev.filter(n => n.id !== note.id));
    if (noteEditorState.note?.id === note.id) {
      closeNoteEditor();
    }
  }, [noteEditorState.note, closeNoteEditor]);

  const toggleNotePin = useCallback((note: Note) => {
    setNotes(prevNotes => {
      const willPin = !note.isPinned;
      const updatedNote = { ...note, isPinned: willPin };
      const others = prevNotes.filter(n => n.id !== note.id);
      const pinned = others.filter(n => n.isPinned);
      const unpinned = others.filter(n => !n.isPinned);

      if (willPin) {
        return [updatedNote, ...pinned, ...unpinned];
      } else {
        return [...pinned, updatedNote, ...unpinned];
      }
    });
  }, []);

  const reorderNotes = useCallback((orderedNotes: Note[]) => {
    setNotes(orderedNotes.map((n, idx) => ({ ...n, orderIndex: idx })));
  }, []);

  // Task actions
  const openCreateTask = useCallback(() => {
    setTaskEditorState({ isOpen: true, task: null });
  }, []);

  const openEditTask = useCallback((task: Task) => {
    setTaskEditorState({ isOpen: true, task });
  }, []);

  const openTaskById = useCallback((taskId: number) => {
    const task = tasks.find(t => t.id === taskId);
    if (task) {
      setCurrentTab('tasks');
      setTaskEditorState({ isOpen: true, task });
    }
  }, [tasks]);

  const closeTaskEditor = useCallback(() => {
    setTaskEditorState({ isOpen: false, task: null });
  }, []);

  const saveTask = useCallback((
    title: string,
    dueTimestamp: number | null = null,
    reminderEnabled: boolean = true,
    occurrences: ReminderOccurrence[] = [],
    notes: string | null = null
  ) => {
    const currentTask = taskEditorState.task;
    const trimmedTitle = title.trim();

    if (!trimmedTitle) {
      closeTaskEditor();
      return;
    }

    const cleanedNotes = notes?.trim() || null;
    const sortedOccurrences = [...occurrences].sort((a, b) => a.timestamp - b.timestamp);

    setTasks(prevTasks => {
      if (!currentTask) {
        // Create new
        const newTask: Task = {
          id: Date.now(),
          title: trimmedTitle,
          dueDate: null,
          dueTimestamp,
          reminderEnabled,
          reminderTimestamp: dueTimestamp,
          occurrences: sortedOccurrences,
          notes: cleanedNotes,
          isCompleted: false,
          createdAt: Date.now(),
          orderIndex: 0
        };

        const pending = prevTasks.filter(t => !t.isCompleted);
        const completed = prevTasks.filter(t => t.isCompleted);
        return [newTask, ...pending, ...completed];
      } else {
        // Update existing
        return prevTasks.map(t =>
          t.id === currentTask.id
            ? {
                ...t,
                title: trimmedTitle,
                dueDate: null,
                dueTimestamp,
                reminderEnabled,
                reminderTimestamp: dueTimestamp,
                occurrences: sortedOccurrences,
                notes: cleanedNotes
              }
            : t
        );
      }
    });

    closeTaskEditor();
  }, [taskEditorState.task, closeTaskEditor]);

  const deleteTask = useCallback((task: Task) => {
    setTasks(prev => prev.filter(t => t.id !== task.id));
    if (taskEditorState.task?.id === task.id) {
      closeTaskEditor();
    }
  }, [taskEditorState.task, closeTaskEditor]);

  const toggleTaskComplete = useCallback((task: Task) => {
    setTasks(prev =>
      prev.map(t => {
        if (t.id === task.id) {
          const willComplete = !t.isCompleted;
          return {
            ...t,
            isCompleted: willComplete,
            completedAt: willComplete ? Date.now() : null
          };
        }
        return t;
      })
    );
  }, []);

  const reorderTasks = useCallback((orderedTasks: Task[]) => {
    setTasks(prev => {
      const completed = prev.filter(t => t.isCompleted);
      const reorderedPending = orderedTasks.map((t, idx) => ({ ...t, orderIndex: idx }));
      return [...reorderedPending, ...completed];
    });
  }, []);

  const dismissActiveAlert = useCallback(() => {
    setActiveAlertTask(null);
  }, []);

  return (
    <FragmentsContext.Provider
      value={{
        notes,
        tasks,
        tags,
        currentTab,
        setTab: setCurrentTab,
        noteEditorState,
        taskEditorState,
        openCreateNote,
        openEditNote,
        closeNoteEditor,
        saveNote,
        autoSaveNote,
        deleteNote,
        toggleNotePin,
        reorderNotes,
        createTag,
        deleteTag,
        openCreateTask,
        openEditTask,
        openTaskById,
        closeTaskEditor,
        saveTask,
        deleteTask,
        toggleTaskComplete,
        reorderTasks,
        reminderHealth,
        refreshReminderHealth,
        requestNotificationPermission,
        nextReminderAt,
        activeAlertTask,
        dismissActiveAlert
      }}
    >
      {children}
    </FragmentsContext.Provider>
  );
};

export const useFragments = () => {
  const context = useContext(FragmentsContext);
  if (!context) {
    throw new Error('useFragments must be used within a FragmentsProvider');
  }
  return context;
};
