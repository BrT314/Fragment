import React, { useState } from 'react';
import { Check, ChevronDown, ChevronUp, Plus, Repeat, Bell } from 'lucide-react';
import { Task, ReminderHealth } from '../types';
import { DateUtils } from '../utils/dateUtils';
import { ReminderHealthBanner, ReminderHealthModal } from '../components/ReminderHealthUi';

interface TasksScreenProps {
  tasks: Task[];
  onTaskClick: (task: Task) => void;
  onToggleComplete: (task: Task) => void;
  onReorderTasks: (tasks: Task[]) => void;
  onAddTask: () => void;
  reminderHealth: ReminderHealth;
  nextReminderAt: number | null;
  onRequestPermission: () => Promise<void>;
}

const TaskReminderBadge: React.FC<{ task: Task; isCompleted?: boolean }> = ({ task, isCompleted }) => {
  const occurrencesCount = task.occurrences?.length || 0;
  const hasRepeat = occurrencesCount > 0;
  const hasSingleAlarm = task.reminderEnabled && task.dueTimestamp != null && !hasRepeat;

  if (!hasRepeat && !hasSingleAlarm) return null;

  return (
    <div
      className={`inline-flex items-center gap-1 px-1.5 py-0.5 rounded-md text-[11px] font-semibold shrink-0 ml-2 border ${
        isCompleted
          ? 'bg-[#FAF9F6] text-[#948F87] border-[#EFECE6]'
          : 'bg-[#FDF4E7] text-[#C77A1A] border-[#F09F33]/35'
      }`}
      title={hasRepeat ? `${occurrencesCount} repeat reminders` : '1 reminder set'}
    >
      {hasRepeat ? (
        <>
          <Repeat className="w-3 h-3 stroke-[2.2]" />
          <span>×{occurrencesCount}</span>
        </>
      ) : (
        <>
          <Bell className="w-3 h-3 stroke-[2.2]" />
          <span>1</span>
        </>
      )}
    </div>
  );
};

export const TasksScreen: React.FC<TasksScreenProps> = ({
  tasks,
  onTaskClick,
  onToggleComplete,
  onReorderTasks,
  onAddTask,
  reminderHealth,
  nextReminderAt,
  onRequestPermission
}) => {
  const pendingTasks = tasks.filter(t => !t.isCompleted);
  const completedTasks = tasks.filter(t => t.isCompleted);

  const [isCompletedExpanded, setIsCompletedExpanded] = useState(true);
  const [showHealthModal, setShowHealthModal] = useState(false);
  const [draggedId, setDraggedId] = useState<number | null>(null);

  const subtitle = () => {
    if (pendingTasks.length === 0 && completedTasks.length === 0) return 'All clear';
    if (pendingTasks.length === 0) return 'All tasks completed';
    if (pendingTasks.length === 1) return '1 task pending';
    return `${pendingTasks.length} tasks pending`;
  };

  const handleDragStart = (id: number) => {
    setDraggedId(id);
  };

  const handleDragOver = (e: React.DragEvent) => {
    e.preventDefault();
  };

  const handleDrop = (targetId: number) => {
    if (draggedId === null || draggedId === targetId) return;

    const list = [...pendingTasks];
    const fromIndex = list.findIndex(t => t.id === draggedId);
    const toIndex = list.findIndex(t => t.id === targetId);

    if (fromIndex !== -1 && toIndex !== -1) {
      const [moved] = list.splice(fromIndex, 1);
      list.splice(toIndex, 0, moved);
      onReorderTasks(list);
    }
    setDraggedId(null);
  };

  return (
    <div className="w-full max-w-lg mx-auto px-5 pt-7 pb-28">
      {/* Header */}
      <div className="flex items-start justify-between mb-5">
        <div>
          <h1
            data-testid="tasks_page_title"
            className="text-[34px] font-bold text-[#1E1D1B] tracking-tight leading-none"
          >
            Tasks
          </h1>
          <p className="text-sm font-normal text-[#75716B] mt-1.5">{subtitle()}</p>
        </div>

        <button
          type="button"
          onClick={onAddTask}
          className="w-10 h-10 rounded-full bg-[#F09F33] hover:bg-[#C77A1A] text-white flex items-center justify-center shadow-xs active:scale-95 transition-all"
          title="Add task"
        >
          <Plus className="w-5 h-5" />
        </button>
      </div>

      {/* Reminder Reliability Warning Banner */}
      <ReminderHealthBanner
        health={reminderHealth}
        nextReminderAt={nextReminderAt}
        onReviewClick={() => setShowHealthModal(true)}
        onFixClick={async () => {
          if (!reminderHealth.notificationsEnabled) {
            await onRequestPermission();
          } else {
            setShowHealthModal(true);
          }
        }}
      />

      {tasks.length === 0 ? (
        /* Empty State */
        <div className="py-20 text-center flex flex-col items-center justify-center">
          <p className="text-lg font-medium text-[#1E1D1B]">No tasks yet</p>
          <p className="text-sm text-[#75716B] mt-2 max-w-xs">
            Tap the plus button above or long-press Tasks to capture something to do.
          </p>
        </div>
      ) : (
        <div className="space-y-2.5">
          {/* Pending Tasks (Reorderable) */}
          {pendingTasks.map(task => {
            const formattedDue = DateUtils.formatCardDue(task.dueTimestamp, task.dueDate);
            return (
              <div
                key={task.id}
                draggable
                onDragStart={() => handleDragStart(task.id)}
                onDragOver={handleDragOver}
                onDrop={() => handleDrop(task.id)}
                data-testid={`task_card_${task.id}`}
                onClick={() => onTaskClick(task)}
                className="flex items-center gap-3 p-3.5 bg-white border border-[#EAE7E1] hover:border-[#D4CFC6] rounded-2xl shadow-xs cursor-pointer transition-all active:scale-[0.99] text-left"
              >
                {/* Circular Checkbox */}
                <button
                  type="button"
                  onClick={e => {
                    e.stopPropagation();
                    onToggleComplete(task);
                  }}
                  data-testid={`task_checkbox_${task.id}`}
                  className="w-8 h-8 rounded-full flex items-center justify-center shrink-0 hover:bg-black/5 transition-all"
                >
                  <div className="w-[22px] h-[22px] rounded-full border-[1.5px] border-[#A39F98] hover:border-[#F09F33] transition-colors" />
                </button>

                {/* Content */}
                <div className="flex-1 min-w-0">
                  <div className="flex items-start justify-between gap-1.5">
                    <p className="text-[15px] font-medium text-[#1E1D1B] leading-snug line-clamp-2">
                      {task.title}
                    </p>
                    <TaskReminderBadge task={task} />
                  </div>
                  {formattedDue && (
                    <p className="text-xs font-medium text-[#E58B24] mt-1">
                      {formattedDue}
                    </p>
                  )}
                </div>
              </div>
            );
          })}

          {/* Completed Section */}
          {completedTasks.length > 0 && (
            <div className="pt-4">
              <button
                type="button"
                onClick={() => setIsCompletedExpanded(!isCompletedExpanded)}
                className="w-full flex items-center justify-between py-2 px-1 text-xs font-semibold text-[#75716B] tracking-wider uppercase"
              >
                <span>Completed ({completedTasks.length})</span>
                {isCompletedExpanded ? (
                  <ChevronUp className="w-4 h-4 text-[#75716B]" />
                ) : (
                  <ChevronDown className="w-4 h-4 text-[#75716B]" />
                )}
              </button>

              {isCompletedExpanded && (
                <div className="space-y-2 mt-2">
                  {completedTasks.map(task => {
                    const formattedDue = DateUtils.formatCardDue(task.dueTimestamp, task.dueDate);
                    return (
                      <div
                        key={`completed_${task.id}`}
                        data-testid={`completed_task_card_${task.id}`}
                        onClick={() => onTaskClick(task)}
                        className="flex items-center gap-3 p-3 bg-[#FAF9F6] border border-[#EFECE6] rounded-2xl cursor-pointer text-left opacity-80 hover:opacity-100 transition-opacity"
                      >
                        {/* Checked Checkbox */}
                        <button
                          type="button"
                          onClick={e => {
                            e.stopPropagation();
                            onToggleComplete(task);
                          }}
                          data-testid={`completed_checkbox_${task.id}`}
                          className="w-8 h-8 rounded-full flex items-center justify-center shrink-0 hover:bg-black/5"
                        >
                          <div className="w-[22px] h-[22px] rounded-full bg-[#F09F33] border-[1.5px] border-[#F09F33] flex items-center justify-center text-white">
                            <Check className="w-3.5 h-3.5 stroke-[2.5]" />
                          </div>
                        </button>

                        {/* Title with Strikethrough */}
                        <div className="flex-1 min-w-0">
                          <div className="flex items-start justify-between gap-1.5">
                            <p className="text-sm font-normal text-[#948F87] line-through line-clamp-2">
                              {task.title}
                            </p>
                            <TaskReminderBadge task={task} isCompleted />
                          </div>
                          {formattedDue && (
                            <p className="text-[11px] font-normal text-[#A39F98] mt-0.5">
                              {formattedDue}
                            </p>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* Health Dialog */}
      <ReminderHealthModal
        isOpen={showHealthModal}
        health={reminderHealth}
        nextReminderAt={nextReminderAt}
        onDismiss={() => setShowHealthModal(false)}
        onRequestPermission={onRequestPermission}
      />
    </div>
  );
};
