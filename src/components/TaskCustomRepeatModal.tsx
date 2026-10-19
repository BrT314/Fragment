import React, { useState } from 'react';
import { Repeat, Calendar, Trash2, Plus } from 'lucide-react';
import { ReminderOccurrence } from '../types';
import { DateUtils } from '../utils/dateUtils';
import { TaskReminderTimePickerModal } from './TaskReminderTimePickerModal';

interface TaskCustomRepeatModalProps {
  isOpen: boolean;
  occurrences: ReminderOccurrence[];
  onDismiss: () => void;
  onSave: (occurrences: ReminderOccurrence[]) => void;
}

export const TaskCustomRepeatModal: React.FC<TaskCustomRepeatModalProps> = ({
  isOpen,
  occurrences,
  onDismiss,
  onSave
}) => {
  const [currentList, setCurrentList] = useState<ReminderOccurrence[]>(() =>
    [...occurrences].sort((a, b) => a.timestamp - b.timestamp)
  );

  const [isPickerOpen, setIsPickerOpen] = useState(false);
  const [pickerTargetId, setPickerTargetId] = useState<string | null>(null);
  const [pickerInitialTimestamp, setPickerInitialTimestamp] = useState<number | null>(null);

  React.useEffect(() => {
    if (isOpen) {
      setCurrentList([...occurrences].sort((a, b) => a.timestamp - b.timestamp));
    }
  }, [isOpen, occurrences]);

  if (!isOpen) return null;

  const handleDone = () => {
    const sorted = [...currentList].sort((a, b) => a.timestamp - b.timestamp);
    onSave(sorted);
    onDismiss();
  };

  const handleRemove = (id: string) => {
    setCurrentList(prev => prev.filter(occ => occ.id !== id));
  };

  const handleOpenAdd = () => {
    setPickerTargetId(null);
    setPickerInitialTimestamp(null);
    setIsPickerOpen(true);
  };

  const handleOpenEdit = (occ: ReminderOccurrence) => {
    setPickerTargetId(occ.id);
    setPickerInitialTimestamp(occ.timestamp);
    setIsPickerOpen(true);
  };

  const handleConfirmPicker = (timestamp: number) => {
    if (pickerTargetId === null) {
      const newOcc: ReminderOccurrence = {
        id: Math.random().toString(36).substring(2, 9) + Date.now().toString(36),
        timestamp
      };
      setCurrentList(prev => [...prev, newOcc].sort((a, b) => a.timestamp - b.timestamp));
    } else {
      setCurrentList(prev =>
        prev
          .map(occ => (occ.id === pickerTargetId ? { ...occ, timestamp } : occ))
          .sort((a, b) => a.timestamp - b.timestamp)
      );
    }
    setIsPickerOpen(false);
  };

  return (
    <>
      <div className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-0 sm:p-4 bg-black/50 backdrop-blur-xs transition-opacity animate-in fade-in duration-200">
        <div
          className="w-full sm:max-w-md bg-white rounded-t-3xl sm:rounded-3xl shadow-2xl overflow-hidden flex flex-col max-h-[90vh] animate-in slide-in-from-bottom duration-250"
          data-testid="task_custom_repeat_sheet"
        >
          {/* Header */}
          <div className="flex items-center justify-between px-5 py-3.5 border-b border-[#EFECE6]">
            <button
              type="button"
              onClick={onDismiss}
              data-testid="repeat_cancel_button"
              className="text-sm font-medium text-[#75716B] hover:text-[#1E1D1B] py-1 px-2"
            >
              Cancel
            </button>
            <h2 className="text-base font-semibold text-[#1E1D1B]" data-testid="repeat_sheet_title">
              Repeat
            </h2>
            <button
              type="button"
              onClick={handleDone}
              data-testid="repeat_done_button"
              className="px-4 py-1.5 text-sm font-semibold text-white bg-[#F09F33] hover:bg-[#C77A1A] rounded-full transition-colors active:scale-95"
            >
              Done
            </button>
          </div>

          {/* Content */}
          <div className="p-5 overflow-y-auto no-scrollbar flex-1">
            {currentList.length === 0 ? (
              <div className="flex flex-col items-center justify-center py-10 px-4 text-center">
                <div className="w-16 h-16 rounded-2xl bg-[#F7F6F2] border border-[#EAE7E1] flex items-center justify-center text-[#F09F33] mb-4">
                  <Repeat className="w-7 h-7" />
                </div>
                <h3 className="text-base font-semibold text-[#1E1D1B] mb-1">No custom occurrences</h3>
                <p className="text-xs text-[#75716B] max-w-xs leading-relaxed mb-5">
                  Add specific dates and times when you want to receive reminders for this task.
                </p>
                <button
                  type="button"
                  onClick={handleOpenAdd}
                  data-testid="add_occurrence_button"
                  className="inline-flex items-center gap-1.5 px-5 py-2.5 text-sm font-semibold text-white bg-[#F09F33] hover:bg-[#C77A1A] rounded-full shadow-xs active:scale-95 transition-all"
                >
                  <Plus className="w-4 h-4" />
                  <span>Add date & time</span>
                </button>
              </div>
            ) : (
              <div>
                <p className="text-xs font-semibold text-[#75716B] tracking-wider mb-2.5">
                  SCHEDULED OCCURRENCES
                </p>
                <div className="space-y-2 mb-4">
                  {currentList.map((occ, idx) => (
                    <div
                      key={occ.id}
                      data-testid={`occurrence_card_${idx}`}
                      className="flex items-center justify-between p-3.5 bg-[#F7F6F2] border border-[#EAE7E1] rounded-2xl hover:border-[#D4CFC6] transition-all cursor-pointer"
                      onClick={() => handleOpenEdit(occ)}
                    >
                      <div className="flex items-center gap-3">
                        <Calendar className="w-4 h-4 text-[#F09F33] shrink-0" />
                        <span className="text-sm font-medium text-[#1E1D1B]">
                          {DateUtils.formatDetailedDateTime(occ.timestamp)}
                        </span>
                      </div>
                      <button
                        type="button"
                        onClick={e => {
                          e.stopPropagation();
                          handleRemove(occ.id);
                        }}
                        data-testid={`delete_occurrence_${occ.id}`}
                        className="p-1.5 text-[#A39F98] hover:text-[#1E1D1B] hover:bg-black/5 rounded-lg transition-colors"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>
                  ))}
                </div>

                <button
                  type="button"
                  onClick={handleOpenAdd}
                  data-testid="add_occurrence_button"
                  className="w-full flex items-center justify-center gap-2 py-3 px-4 bg-white border border-[#EAE7E1] hover:border-[#F09F33]/50 rounded-2xl text-sm font-medium text-[#F09F33] transition-all active:scale-[0.99] shadow-xs"
                >
                  <Plus className="w-4 h-4" />
                  <span>Add date and time</span>
                </button>
              </div>
            )}
          </div>
        </div>
      </div>

      <TaskReminderTimePickerModal
        isOpen={isPickerOpen}
        initialTimestamp={pickerInitialTimestamp}
        title={pickerTargetId ? 'Edit Occurrence' : 'Add Occurrence'}
        onDismiss={() => setIsPickerOpen(false)}
        onConfirm={handleConfirmPicker}
      />
    </>
  );
};
