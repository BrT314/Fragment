import React from 'react';
import { useFragments } from './context/FragmentsContext';
import { NotesScreen } from './screens/NotesScreen';
import { TasksScreen } from './screens/TasksScreen';
import { DataScreen } from './screens/DataScreen';
import { FragmentsBottomNav } from './components/FragmentsBottomNav';
import { NoteEditorModal } from './components/NoteEditorModal';
import { TaskEditorModal } from './components/TaskEditorModal';
import { Bell, X } from 'lucide-react';

export const App: React.FC = () => {
  const {
    notes,
    tasks,
    currentTab,
    setTab,
    noteEditorState,
    taskEditorState,
    openCreateNote,
    openEditNote,
    closeNoteEditor,
    saveNote,
    deleteNote,
    toggleNotePin,
    reorderNotes,
    openCreateTask,
    openEditTask,
    closeTaskEditor,
    saveTask,
    deleteTask,
    toggleTaskComplete,
    reorderTasks,
    reminderHealth,
    requestNotificationPermission,
    nextReminderAt,
    activeAlertTask,
    dismissActiveAlert
  } = useFragments();

  const handleTabLongPress = (tab: 'notes' | 'data' | 'tasks') => {
    if (tab === 'notes') {
      setTab('notes');
      openCreateNote();
    } else if (tab === 'tasks') {
      setTab('tasks');
      openCreateTask();
    } else {
      setTab('data');
    }
  };

  return (
    <div className="min-h-screen bg-[#F7F6F2] text-[#1E1D1B] flex flex-col font-sans select-none antialiased">
      {/* Active Reminder Toast Banner (In-app alert fallback) */}
      {activeAlertTask && (
        <div className="fixed top-4 left-4 right-4 z-50 max-w-md mx-auto bg-[#1E1D1B] text-white p-4 rounded-2xl shadow-xl flex items-center justify-between gap-3 animate-in slide-in-from-top duration-300">
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-8 h-8 rounded-full bg-[#F09F33] flex items-center justify-center shrink-0">
              <Bell className="w-4 h-4 text-white" />
            </div>
            <div className="min-w-0">
              <p className="text-xs font-semibold text-[#F09F33] uppercase tracking-wider">
                Reminder Due
              </p>
              <p className="text-sm font-medium truncate">{activeAlertTask.title}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={dismissActiveAlert}
            className="p-1.5 rounded-full hover:bg-white/10 text-[#A39F98] hover:text-white"
          >
            <X className="w-5 h-5" />
          </button>
        </div>
      )}

      {/* Main View Area */}
      <main className="flex-1 overflow-x-hidden">
        {currentTab === 'notes' && (
          <NotesScreen
            notes={notes}
            onNoteClick={openEditNote}
            onTogglePin={toggleNotePin}
            onDeleteNote={deleteNote}
            onReorderNotes={reorderNotes}
            onAddNote={openCreateNote}
          />
        )}
        {currentTab === 'data' && <DataScreen />}
        {currentTab === 'tasks' && (
          <TasksScreen
            tasks={tasks}
            onTaskClick={openEditTask}
            onToggleComplete={toggleTaskComplete}
            onReorderTasks={reorderTasks}
            onAddTask={openCreateTask}
            reminderHealth={reminderHealth}
            nextReminderAt={nextReminderAt}
            onRequestPermission={requestNotificationPermission}
          />
        )}
      </main>

      {/* Bottom Navigation */}
      <FragmentsBottomNav
        currentTab={currentTab}
        onTabSelected={setTab}
        onTabLongPress={handleTabLongPress}
      />

      {/* Full-screen Note Editor */}
      <NoteEditorModal
        isOpen={noteEditorState.isOpen}
        noteToEdit={noteEditorState.note}
        initialTagIds={noteEditorState.initialTagIds}
        onDismiss={closeNoteEditor}
        onSave={saveNote}
        onDelete={deleteNote}
      />

      {/* Task Editor Sheet */}
      <TaskEditorModal
        isOpen={taskEditorState.isOpen}
        taskToEdit={taskEditorState.task}
        onDismiss={closeTaskEditor}
        onSave={saveTask}
        onDelete={deleteTask}
        reminderHealth={reminderHealth}
        onRequestPermission={requestNotificationPermission}
      />
    </div>
  );
};
