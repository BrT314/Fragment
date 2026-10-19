import React, { useState, useEffect } from 'react';
import { Calendar as CalendarIcon, Clock, ChevronLeft, ChevronRight } from 'lucide-react';
import { Numeric24HourTimePicker } from './Numeric24HourTimePicker';

interface TaskReminderTimePickerModalProps {
  isOpen: boolean;
  initialTimestamp?: number | null;
  title?: string;
  onDismiss: () => void;
  onConfirm: (timestamp: number) => void;
}

export const TaskReminderTimePickerModal: React.FC<TaskReminderTimePickerModalProps> = ({
  isOpen,
  initialTimestamp,
  title = 'Set Date & Time',
  onDismiss,
  onConfirm
}) => {
  const [activeTab, setActiveTab] = useState<'DATE' | 'TIME'>('DATE');

  const [date, setDate] = useState(() => {
    if (initialTimestamp) return new Date(initialTimestamp);
    const d = new Date();
    d.setHours(d.getHours() + 1, 0, 0, 0);
    return d;
  });

  const [selectedYear, setSelectedYear] = useState<number>(date.getFullYear());
  const [selectedMonth, setSelectedMonth] = useState<number>(date.getMonth()); // 0-11
  const [selectedDay, setSelectedDay] = useState<number>(date.getDate());
  const [selectedHour, setSelectedHour] = useState<number>(date.getHours());
  const [selectedMinute, setSelectedMinute] = useState<number>(date.getMinutes());

  // View calendar month / year navigation
  const [viewYear, setViewYear] = useState<number>(date.getFullYear());
  const [viewMonth, setViewMonth] = useState<number>(date.getMonth());

  useEffect(() => {
    if (isOpen) {
      const d = initialTimestamp ? new Date(initialTimestamp) : new Date();
      if (!initialTimestamp) {
        d.setHours(d.getHours() + 1, 0, 0, 0);
      }
      setDate(d);
      setSelectedYear(d.getFullYear());
      setSelectedMonth(d.getMonth());
      setSelectedDay(d.getDate());
      setSelectedHour(d.getHours());
      setSelectedMinute(d.getMinutes());
      setViewYear(d.getFullYear());
      setViewMonth(d.getMonth());
      setActiveTab('DATE');
    }
  }, [isOpen, initialTimestamp]);

  if (!isOpen) return null;

  const handleSave = () => {
    const finalDate = new Date(selectedYear, selectedMonth, selectedDay, selectedHour, selectedMinute, 0, 0);
    onConfirm(finalDate.getTime());
  };

  const handlePrevMonth = () => {
    if (viewMonth === 0) {
      setViewMonth(11);
      setViewYear(y => y - 1);
    } else {
      setViewMonth(m => m - 1);
    }
  };

  const handleNextMonth = () => {
    if (viewMonth === 11) {
      setViewMonth(0);
      setViewYear(y => y + 1);
    } else {
      setViewMonth(m => m + 1);
    }
  };

  const monthNames = [
    'January', 'February', 'March', 'April', 'May', 'June',
    'July', 'August', 'September', 'October', 'November', 'December'
  ];
  const shortMonthNames = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const dayNames = ['S', 'M', 'T', 'W', 'T', 'F', 'S'];

  const daysInMonth = new Date(viewYear, viewMonth + 1, 0).getDate();
  const firstDayOfWeek = new Date(viewYear, viewMonth, 1).getDay();

  const formattedDisplayDate = `${shortMonthNames[selectedMonth]} ${selectedDay}, ${selectedYear}`;
  const formattedDisplayTime = `${String(selectedHour).padStart(2, '0')}:${String(selectedMinute).padStart(2, '0')}`;

  const today = new Date();
  const isToday = (day: number) =>
    today.getFullYear() === viewYear && today.getMonth() === viewMonth && today.getDate() === day;
  const isSelected = (day: number) =>
    selectedYear === viewYear && selectedMonth === viewMonth && selectedDay === day;

  return (
    <div className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-0 sm:p-4 bg-black/50 backdrop-blur-xs transition-opacity animate-in fade-in duration-200">
      <div
        className="w-full sm:max-w-md bg-white rounded-t-3xl sm:rounded-3xl shadow-2xl overflow-hidden flex flex-col max-h-[90vh] animate-in slide-in-from-bottom duration-250"
        data-testid="task_reminder_picker_sheet"
      >
        {/* Top Header */}
        <div className="flex items-center justify-between px-5 py-3.5 border-b border-[#EFECE6]">
          <button
            type="button"
            onClick={onDismiss}
            data-testid="reminder_cancel_button"
            className="text-sm font-medium text-[#75716B] hover:text-[#1E1D1B] transition-colors py-1 px-2"
          >
            Cancel
          </button>
          <h2 className="text-base font-semibold text-[#1E1D1B]">{title}</h2>
          <button
            type="button"
            onClick={handleSave}
            data-testid="reminder_save_button"
            className="px-4 py-1.5 text-sm font-semibold text-white bg-[#F09F33] hover:bg-[#C77A1A] rounded-full transition-colors active:scale-95"
          >
            Save
          </button>
        </div>

        {/* Scrollable Container */}
        <div className="p-5 overflow-y-auto no-scrollbar flex-1">
          {/* Date & Time Segmented Control */}
          <div className="p-1 bg-[#F7F6F2] border border-[#EAE7E1] rounded-2xl flex gap-1 mb-5">
            <button
              type="button"
              onClick={() => setActiveTab('DATE')}
              data-testid="reminder_date_pill"
              className={`flex-1 py-2.5 px-3 rounded-xl flex items-center justify-center gap-2 text-sm font-medium transition-all ${
                activeTab === 'DATE'
                  ? 'bg-white border border-[#EAE7E1] text-[#1E1D1B] font-semibold shadow-xs'
                  : 'text-[#75716B] hover:text-[#1E1D1B]'
              }`}
            >
              <CalendarIcon className={`w-4 h-4 ${activeTab === 'DATE' ? 'text-[#F09F33]' : 'text-[#A39F98]'}`} />
              <span>{formattedDisplayDate}</span>
            </button>

            <button
              type="button"
              onClick={() => setActiveTab('TIME')}
              data-testid="reminder_time_pill"
              className={`flex-1 py-2.5 px-3 rounded-xl flex items-center justify-center gap-2 text-sm font-medium transition-all ${
                activeTab === 'TIME'
                  ? 'bg-white border border-[#EAE7E1] text-[#1E1D1B] font-semibold shadow-xs'
                  : 'text-[#75716B] hover:text-[#1E1D1B]'
              }`}
            >
              <Clock className={`w-4 h-4 ${activeTab === 'TIME' ? 'text-[#F09F33]' : 'text-[#A39F98]'}`} />
              <span>{formattedDisplayTime}</span>
            </button>
          </div>

          {/* Interactive Area */}
          <div className="bg-white border border-[#EAE7E1] rounded-2xl p-4 shadow-xs">
            {activeTab === 'DATE' ? (
              <div>
                {/* Month/Year Nav */}
                <div className="flex items-center justify-between mb-4 px-1">
                  <h3 className="font-semibold text-[#1E1D1B] text-base">
                    {monthNames[viewMonth]} {viewYear}
                  </h3>
                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={handlePrevMonth}
                      className="p-1.5 rounded-lg text-[#75716B] hover:bg-black/5"
                    >
                      <ChevronLeft className="w-5 h-5" />
                    </button>
                    <button
                      type="button"
                      onClick={handleNextMonth}
                      className="p-1.5 rounded-lg text-[#75716B] hover:bg-black/5"
                    >
                      <ChevronRight className="w-5 h-5" />
                    </button>
                  </div>
                </div>

                {/* Day headers */}
                <div className="grid grid-cols-7 gap-1 text-center mb-2">
                  {dayNames.map((d, i) => (
                    <span key={i} className="text-xs font-semibold text-[#A39F98]">
                      {d}
                    </span>
                  ))}
                </div>

                {/* Day grid */}
                <div className="grid grid-cols-7 gap-1 text-center">
                  {Array.from({ length: firstDayOfWeek }).map((_, i) => (
                    <div key={`empty-${i}`} className="h-9" />
                  ))}
                  {Array.from({ length: daysInMonth }).map((_, i) => {
                    const dayNum = i + 1;
                    const selected = isSelected(dayNum);
                    const isTodayDay = isToday(dayNum);
                    return (
                      <button
                        key={`day-${dayNum}`}
                        type="button"
                        onClick={() => {
                          setSelectedDay(dayNum);
                          setSelectedMonth(viewMonth);
                          setSelectedYear(viewYear);
                        }}
                        className={`h-9 w-9 mx-auto rounded-full text-sm font-medium flex items-center justify-center transition-all ${
                          selected
                            ? 'bg-[#F09F33] text-white font-semibold shadow-xs'
                            : isTodayDay
                            ? 'border border-[#F09F33] text-[#F09F33] font-semibold'
                            : 'text-[#1E1D1B] hover:bg-black/5'
                        }`}
                      >
                        {dayNum}
                      </button>
                    );
                  })}
                </div>
              </div>
            ) : (
              <Numeric24HourTimePicker
                initialHour={selectedHour}
                initialMinute={selectedMinute}
                onTimeChange={(h, m) => {
                  setSelectedHour(h);
                  setSelectedMinute(m);
                }}
              />
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
