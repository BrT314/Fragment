import React, { useState, useEffect } from 'react';
import { Delete } from 'lucide-react';

interface Numeric24HourTimePickerProps {
  initialHour: number;
  initialMinute: number;
  onTimeChange: (hour: number, minute: number) => void;
}

type ActiveTimeField = 'HOUR' | 'MINUTE';

export const Numeric24HourTimePicker: React.FC<Numeric24HourTimePickerProps> = ({
  initialHour,
  initialMinute,
  onTimeChange
}) => {
  const [hour, setHour] = useState<number>(Math.max(0, Math.min(23, initialHour)));
  const [minute, setMinute] = useState<number>(Math.max(0, Math.min(59, initialMinute)));
  const [activeField, setActiveField] = useState<ActiveTimeField>('HOUR');
  const [hourBuffer, setHourBuffer] = useState<string | null>(null);
  const [minuteBuffer, setMinuteBuffer] = useState<string | null>(null);

  useEffect(() => {
    setHour(Math.max(0, Math.min(23, initialHour)));
  }, [initialHour]);

  useEffect(() => {
    setMinute(Math.max(0, Math.min(59, initialMinute)));
  }, [initialMinute]);

  const updateTime = (newHour: number, newMinute: number) => {
    const clampedH = Math.max(0, Math.min(23, newHour));
    const clampedM = Math.max(0, Math.min(59, newMinute));
    setHour(clampedH);
    setMinute(clampedM);
    onTimeChange(clampedH, clampedM);
  };

  const handleDigitPress = (digit: number) => {
    if (activeField === 'HOUR') {
      if (hourBuffer === null) {
        if (digit > 2) {
          // 3..9 -> set to 03..09 and advance to minute
          updateTime(digit, minute);
          setHourBuffer(null);
          setActiveField('MINUTE');
        } else {
          setHourBuffer(digit.toString());
          updateTime(digit, minute);
        }
      } else {
        const full = parseInt(hourBuffer + digit, 10);
        if (full >= 0 && full <= 23) {
          updateTime(full, minute);
        } else {
          updateTime(digit, minute);
        }
        setHourBuffer(null);
        setActiveField('MINUTE');
      }
    } else {
      // MINUTE
      if (minuteBuffer === null) {
        if (digit > 5) {
          updateTime(hour, digit);
          setMinuteBuffer(null);
        } else {
          setMinuteBuffer(digit.toString());
          updateTime(hour, digit);
        }
      } else {
        const full = parseInt(minuteBuffer + digit, 10);
        if (full >= 0 && full <= 59) {
          updateTime(hour, full);
        } else {
          updateTime(hour, digit);
        }
        setMinuteBuffer(null);
      }
    }
  };

  const handleBackspace = () => {
    if (activeField === 'MINUTE') {
      if (minuteBuffer !== null) {
        setMinuteBuffer(null);
        updateTime(hour, 0);
      } else {
        updateTime(hour, 0);
        setActiveField('HOUR');
      }
    } else {
      setHourBuffer(null);
      updateTime(0, minute);
    }
  };

  const handleClear = () => {
    if (activeField === 'HOUR') {
      setHourBuffer(null);
      updateTime(0, minute);
    } else {
      setMinuteBuffer(null);
      updateTime(hour, 0);
    }
  };

  const handlePreset = (deltaMinutes: number) => {
    if (deltaMinutes === 0) {
      const now = new Date();
      updateTime(now.getHours(), now.getMinutes());
      setHourBuffer(null);
      setMinuteBuffer(null);
      return;
    }
    const d = new Date();
    d.setHours(hour, minute, 0, 0);
    d.setMinutes(d.getMinutes() + deltaMinutes);
    updateTime(d.getHours(), d.getMinutes());
  };

  return (
    <div className="flex flex-col items-center w-full px-2 py-1 select-none" data-testid="numeric_time_picker">
      {/* [ HH ] : [ MM ] display */}
      <div className="flex items-center justify-center my-3 gap-2.5">
        <button
          type="button"
          onClick={() => {
            setActiveField('HOUR');
            setHourBuffer(null);
          }}
          data-testid="time_hour_input"
          className={`w-[84px] h-[68px] rounded-2xl flex items-center justify-center transition-all ${
            activeField === 'HOUR'
              ? 'border-2 border-[#F09F33] bg-[#F09F33]/10 text-[#F09F33]'
              : 'border border-[#EAE7E1] bg-[#F7F6F2] text-[#1E1D1B]'
          }`}
        >
          <span className="text-3xl font-bold tracking-tight">
            {String(hour).padStart(2, '0')}
          </span>
        </button>

        <span className="text-3xl font-bold text-[#1E1D1B] px-1">:</span>

        <button
          type="button"
          onClick={() => {
            setActiveField('MINUTE');
            setMinuteBuffer(null);
          }}
          data-testid="time_minute_input"
          className={`w-[84px] h-[68px] rounded-2xl flex items-center justify-center transition-all ${
            activeField === 'MINUTE'
              ? 'border-2 border-[#F09F33] bg-[#F09F33]/10 text-[#F09F33]'
              : 'border border-[#EAE7E1] bg-[#F7F6F2] text-[#1E1D1B]'
          }`}
        >
          <span className="text-3xl font-bold tracking-tight">
            {String(minute).padStart(2, '0')}
          </span>
        </button>
      </div>

      <p className="text-xs font-medium text-[#75716B] mb-3">
        {activeField === 'HOUR' ? 'Enter Hour (00–23)' : 'Enter Minute (00–59)'}
      </p>

      {/* Quick preset chips */}
      <div className="flex items-center justify-center gap-1.5 mb-4">
        {[
          { label: 'Now', delta: 0 },
          { label: '+15m', delta: 15 },
          { label: '+30m', delta: 30 },
          { label: '+1h', delta: 60 }
        ].map(preset => (
          <button
            key={preset.label}
            type="button"
            onClick={() => handlePreset(preset.delta)}
            className="px-3 py-1.5 text-xs font-medium bg-[#F7F6F2] border border-[#EAE7E1] text-[#75716B] rounded-full hover:bg-black/5 active:scale-95 transition-all"
          >
            {preset.label}
          </button>
        ))}
      </div>

      {/* 3x4 Keypad Grid */}
      <div className="w-[260px] grid grid-cols-3 gap-2">
        {[1, 2, 3, 4, 5, 6, 7, 8, 9].map(num => (
          <button
            key={num}
            type="button"
            onClick={() => handleDigitPress(num)}
            data-testid={`time_digit_${num}`}
            className="h-12 rounded-xl bg-white border border-[#EAE7E1] text-lg font-semibold text-[#1E1D1B] flex items-center justify-center hover:bg-black/5 active:scale-95 transition-all shadow-xs"
          >
            {num}
          </button>
        ))}
        <button
          type="button"
          onClick={handleClear}
          className="h-12 rounded-xl bg-white border border-[#EAE7E1] text-base font-semibold text-[#A39F98] flex items-center justify-center hover:bg-black/5 active:scale-95 transition-all shadow-xs"
        >
          C
        </button>
        <button
          type="button"
          onClick={() => handleDigitPress(0)}
          data-testid="time_digit_0"
          className="h-12 rounded-xl bg-white border border-[#EAE7E1] text-lg font-semibold text-[#1E1D1B] flex items-center justify-center hover:bg-black/5 active:scale-95 transition-all shadow-xs"
        >
          0
        </button>
        <button
          type="button"
          onClick={handleBackspace}
          data-testid="time_key_backspace"
          className="h-12 rounded-xl bg-white border border-[#EAE7E1] text-[#75716B] flex items-center justify-center hover:bg-black/5 active:scale-95 transition-all shadow-xs"
        >
          <Delete className="w-5 h-5" />
        </button>
      </div>
    </div>
  );
};
