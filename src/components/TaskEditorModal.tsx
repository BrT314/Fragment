import React, { useState, useEffect } from 'react';
import {
  Info,
  Trash2,
  Calendar as CalendarIcon,
  Repeat,
  Bell,
  ChevronRight
} from 'lucide-react';
import { Task, ReminderOccurrence, ReminderHealth } from '../types';
import { DateUtils } from '../utils/dateUtils';
import { TaskReminderTimePickerModal } from './TaskReminderTimePickerModal';
import { TaskCustomRepeatModal } from './TaskCustomRepeatModal';
import { ReminderReliabilityNotice, ReminderHealthModal } from './ReminderHealthUi';

interface TaskEditorModalProps {
  isOpen: boolean;
  taskToEdit: Task | null;
  onDismiss: () => void;
  onSave: (
    title: string,
    dueTimestamp: number | null,
    reminderEnabled: boolean,
    occurrences: ReminderOccurrence[],
    notes: string | null
  ) => void;
  onDelete: (task: Task) => void;
  reminderHealth: ReminderHealth;
  onRequestPermission: () => Promise<void>;
}

export const TaskEditorModal: React.FC<TaskEditorModalProps> = ({
  isOpen,
  taskToEdit,
  onDismiss,
  onSave,
  onDelete,
  reminderHealth,
  onRequestPermission
}) => {
  const [title, setTitle] = useState('');
  const [dueTimestamp, setDueTimestamp] = useState<number | null>(null);
  const [alarmEnabled, setAlarmEnabled] = useState(false);
  const [customOccurrences, setCustomOccurrences] = useState<ReminderOccurrence[]>([]);
  const [notes, setNotes] = useState('');

  const [showInfoDialog, setShowInfoDialog] = useState(false);
  const [showTimeChooser, setShowTimeChooser] = useState(false);
  const [showCustomRepeatModal, setShowCustomRepeatModal] = useState(false);
  const [showReminderHealthDialog, setShowReminderHealthDialog] = useState(false);

  useEffect(() => {
    if (isOpen) {
      setTitle(taskToEdit?.title || '');
      setDueTimestamp(taskToEdit?.dueTimestamp || null);
      setAlarmEnabled(taskToEdit ? taskToEdit.reminderEnabled : true);
      setCustomOccurrences(taskToEdit?.occurrences || []);
      setNotes(taskToEdit?.notes || '');
    }
  }, [isOpen, taskToEdit]);

  if (!isOpen) return null;

  const handleSave = async () => {
    if (!title.trim()) return;
    const hasReminders = alarmEnabled && (dueTimestamp !== null || customOccurrences.length > 0);
    if (hasReminders && !reminderHealth.notificationsEnabled) {
      await onRequestPermission();
    }
    onSave(title, dueTimestamp, alarmEnabled, customOccurrences, notes);
  };

  const handleToggleAlarm = async (checked: boolean) => {
    setAlarmEnabled(checked);
    if (checked && !reminderHealth.notificationsEnabled) {
      await onRequestPermission();
    }
  };

  const hasFuture = () => {
    const now = Date.now();
    if (dueTimestamp && dueTimestamp > now) return true;
    return customOccurrences.some(occ => occ.timestamp > now);
  };

  return (
    <>
      <div className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-0 sm:p-4 bg-black/50 backdrop-blur-xs transition-opacity animate-in fade-in duration-200">
        <div
          className="w-full sm:max-w-md bg-white rounded-t-3xl sm:rounded-3xl shadow-2xl overflow-hidden flex flex-col max-h-[92vh] animate-in slide-in-from-bottom duration-250"
          data-testid="task_editor_sheet"
        >
          {/* Header */}
          <div className="flex items-center justify-between px-6 py-4 border-b border-[#EFECE6]">
            <h2 className="text-base font-semibold text-[#1E1D1B]">
              {taskToEdit ? 'Task' : 'New Task'}
            </h2>

            <div className="flex items-center gap-1.5">
              {taskToEdit && (
                <>
                  <button
                    type="button"
                    onClick={() => setShowInfoDialog(true)}
                    data-testid="task_info_button"
                    className="w-9 h-9 rounded-full flex items-center justify-center text-[#75716B] hover:bg-black/5 transition-colors"
                  >
                    <Info className="w-5 h-5" />
                  </button>

                  <button
                    type="button"
                    onClick={() => onDelete(taskToEdit)}
                    data-testid="task_delete_button"
                    className="w-9 h-9 rounded-full flex items-center justify-center text-[#75716B] hover:text-red-600 hover:bg-black/5 transition-colors"
                  >
                    <Trash2 className="w-5 h-5" />
                  </button>
                </>
              )}

              <button
                type="button"
                onClick={handleSave}
                disabled={!title.trim()}
                data-testid="task_save_button"
                className={`ml-1 px-5 py-2 text-sm font-semibold text-white rounded-full transition-all active:scale-95 shadow-xs ${
                  title.trim()
                    ? 'bg-[#F09F33] hover:bg-[#C77A1A]'
                    : 'bg-[#F09F33]/40 cursor-not-allowed'
                }`}
              >
                Save
              </button>
            </div>
          </div>

          {/* Form Content */}
          <div className="p-6 overflow-y-auto no-scrollbar flex-1 space-y-5">
            {/* Title Input */}
            <div>
              <textarea
                value={title}
                onChange={e => setTitle(e.target.value)}
                placeholder="What needs to be done?"
                data-testid="task_title_input"
                rows={2}
                className="w-full text-lg font-medium text-[#1E1D1B] placeholder-[#A39F98] bg-transparent outline-none resize-none leading-relaxed"
                autoFocus={!taskToEdit}
              />
            </div>

            {/* Due & Scheduling Section */}
            <div>
              <label className="block text-xs font-semibold text-[#75716B] tracking-wide uppercase mb-2">
                Due
              </label>

              <div className="bg-[#F7F6F2] border border-[#EAE7E1] rounded-2xl p-3.5 space-y-3">
                {/* 1. Due Date & Time Row */}
                {dueTimestamp === null ? (
                  <div
                    onClick={() => setShowTimeChooser(true)}
                    data-testid="add_deadline_button"
                    className="flex items-center gap-2.5 py-1.5 cursor-pointer text-[#F09F33] hover:opacity-85 transition-opacity"
                  >
                    <CalendarIcon className="w-4 h-4 shrink-0" />
                    <span className="text-sm font-medium">Add date & time</span>
                  </div>
                ) : (
                  <div className="flex items-center justify-between py-1">
                    <div
                      onClick={() => setShowTimeChooser(true)}
                      data-testid="due_date_display"
                      className="flex items-center gap-2.5 cursor-pointer flex-1"
                    >
                      <CalendarIcon className="w-4 h-4 text-[#F09F33] shrink-0" />
                      <div>
                        <div className="text-sm font-medium text-[#1E1D1B]">
                          {DateUtils.formatDueDate(dueTimestamp)}
                        </div>
                        <div className="text-xs text-[#75716B]">
                          {DateUtils.formatDueTime(dueTimestamp)}
                        </div>
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => setDueTimestamp(null)}
                      className="text-xs text-[#A39F98] hover:text-[#1E1D1B] px-2 py-1"
                    >
                      Clear
                    </button>
                  </div>
                )}

                <div className="border-t border-[#EFECE6]" />

                {/* 2. Custom Repeat Row */}
                <div
                  onClick={() => setShowCustomRepeatModal(true)}
                  data-testid="task_repeat_button"
                  className="flex items-center justify-between py-1.5 cursor-pointer group"
                >
                  <div className="flex items-center gap-2.5">
                    <Repeat className="w-4 h-4 text-[#75716B] shrink-0" />
                    <div>
                      <div className="text-sm font-medium text-[#1E1D1B]">Repeat</div>
                      <div className="text-xs text-[#A39F98]">
                        {customOccurrences.length === 0
                          ? 'No custom occurrences'
                          : customOccurrences.length === 1
                          ? '1 custom reminder'
                          : `${customOccurrences.length} custom reminders`}
                      </div>
                    </div>
                  </div>

                  <div className="flex items-center gap-1 text-[#F09F33]">
                    <span className="text-xs font-medium">
                      {customOccurrences.length === 0 ? 'Add' : customOccurrences.length}
                    </span>
                    <ChevronRight className="w-3.5 h-3.5 text-[#A39F98] group-hover:translate-x-0.5 transition-transform" />
                  </div>
                </div>

                <div className="border-t border-[#EFECE6]" />

                {/* 3. Alarm Switch Row */}
                <div className="flex items-center justify-between py-1.5">
                  <div className="flex items-center gap-2.5">
                    <Bell
                      className={`w-4 h-4 shrink-0 ${
                        alarmEnabled ? 'text-[#F09F33]' : 'text-[#75716B]'
                      }`}
                    />
                    <div>
                      <div className="text-sm font-medium text-[#1E1D1B]">Alarm notification</div>
                      <div className="text-xs text-[#A39F98]">Alert at scheduled date & times</div>
                    </div>
                  </div>

                  <label className="relative inline-flex items-center cursor-pointer">
                    <input
                      type="checkbox"
                      checked={alarmEnabled}
                      onChange={e => handleToggleAlarm(e.target.checked)}
                      data-testid="task_alarm_switch"
                      className="sr-only peer"
                    />
                    <div className="w-11 h-6 bg-[#E5E5EA] peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:rounded-full after:h-5 after:w-5 after:transition-all peer-checked:bg-[#F09F33]"></div>
                  </label>
                </div>

                {alarmEnabled && (
                  <ReminderReliabilityNotice
                    health={reminderHealth}
                    hasScheduledTime={hasFuture()}
                    onReviewClick={() => setShowReminderHealthDialog(true)}
                  />
                )}
              </div>
            </div>

            {/* Notes Section */}
            <div>
              <label className="block text-xs font-semibold text-[#75716B] tracking-wide uppercase mb-2">
                Notes
              </label>
              <textarea
                value={notes}
                onChange={e => setNotes(e.target.value)}
                placeholder="Anything else about this task..."
                data-testid="task_notes_input"
                rows={3}
                className="w-full p-3 bg-transparent border border-[#EAE7E1] rounded-2xl text-sm leading-relaxed text-[#1E1D1B] placeholder-[#A39F98] outline-none focus:border-[#D4CFC6] resize-none"
              />
            </div>
          </div>
        </div>
      </div>

      {/* Info Dialog */}
      {showInfoDialog && taskToEdit && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs transition-opacity animate-in fade-in duration-200">
          <div
            className="w-full max-w-xs bg-white rounded-3xl p-5 shadow-2xl border border-[#EAE7E1] animate-in zoom-in-95 duration-200 text-left"
            data-testid="task_metadata_dialog"
          >
            <h3 className="text-base font-semibold text-[#1E1D1B] mb-4">Task Details</h3>
            <div className="space-y-3 text-xs">
              <div>
                <span className="font-semibold text-[#75716B] block">Created</span>
                <span className="text-sm text-[#1E1D1B]">
                  {DateUtils.formatDetailedDateTime(taskToEdit.createdAt)}
                </span>
              </div>
              <div>
                <span className="font-semibold text-[#75716B] block">Due</span>
                <span className="text-sm text-[#1E1D1B]">
                  {taskToEdit.dueTimestamp
                    ? DateUtils.formatDetailedDateTime(taskToEdit.dueTimestamp)
                    : taskToEdit.dueDate || 'Not set'}
                </span>
              </div>
              <div>
                <span className="font-semibold text-[#75716B] block">Completed</span>
                <span className="text-sm text-[#1E1D1B]">
                  {taskToEdit.isCompleted && taskToEdit.completedAt
                    ? DateUtils.formatDetailedDateTime(taskToEdit.completedAt)
                    : 'Not completed'}
                </span>
              </div>
            </div>
            <div className="mt-5 flex justify-end">
              <button
                type="button"
                onClick={() => setShowInfoDialog(false)}
                data-testid="task_info_close_button"
                className="text-sm font-semibold text-[#F09F33] hover:text-[#C77A1A]"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Due Date & Time Picker */}
      <TaskReminderTimePickerModal
        isOpen={showTimeChooser}
        initialTimestamp={dueTimestamp}
        title="Set Due Date & Time"
        onDismiss={() => setShowTimeChooser(false)}
        onConfirm={ts => {
          setDueTimestamp(ts);
          setShowTimeChooser(false);
        }}
      />

      {/* Custom Repeat Occurrences Sheet */}
      <TaskCustomRepeatModal
        isOpen={showCustomRepeatModal}
        occurrences={customOccurrences}
        onDismiss={() => setShowCustomRepeatModal(false)}
        onSave={updated => {
          setCustomOccurrences(updated);
        }}
      />

      {/* Reminder Reliability Guidance */}
      <ReminderHealthModal
        isOpen={showReminderHealthDialog}
        health={reminderHealth}
        nextReminderAt={dueTimestamp}
        onDismiss={() => setShowReminderHealthDialog(false)}
        onRequestPermission={onRequestPermission}
      />
    </>
  );
};
