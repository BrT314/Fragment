import React, { useRef } from 'react';
import { StickyNote, Archive, CheckCircle2 } from 'lucide-react';
import { ScreenTab } from '../types';

interface FragmentsBottomNavProps {
  currentTab: ScreenTab;
  onTabSelected: (tab: ScreenTab) => void;
  onTabLongPress?: (tab: ScreenTab) => void;
}

export const FragmentsBottomNav: React.FC<FragmentsBottomNavProps> = ({
  currentTab,
  onTabSelected,
  onTabLongPress
}) => {
  const timerRef = useRef<number | null>(null);

  const handleTouchStart = (tab: ScreenTab) => {
    timerRef.current = window.setTimeout(() => {
      if (onTabLongPress) {
        onTabLongPress(tab);
      }
    }, 500);
  };

  const handleTouchEnd = () => {
    if (timerRef.current) {
      clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  return (
    <div className="fixed bottom-0 left-0 right-0 z-40 bg-white border-t border-[#EFECE6] safe-area-pb">
      <div className="max-w-md mx-auto flex items-center justify-around h-16 px-4">
        {/* Notes Tab */}
        <button
          type="button"
          onClick={() => onTabSelected('notes')}
          onContextMenu={e => {
            e.preventDefault();
            if (onTabLongPress) onTabLongPress('notes');
          }}
          onTouchStart={() => handleTouchStart('notes')}
          onTouchEnd={handleTouchEnd}
          data-testid="nav_notes"
          className="flex-1 flex flex-col items-center justify-center py-2 h-full rounded-xl transition-all active:scale-95 group"
        >
          <StickyNote
            className={`w-5 h-5 transition-colors ${
              currentTab === 'notes' ? 'text-[#1E1D1B]' : 'text-[#A39F98] group-hover:text-[#75716B]'
            }`}
          />
          <span
            className={`text-xs mt-1 transition-colors ${
              currentTab === 'notes'
                ? 'font-semibold text-[#1E1D1B]'
                : 'font-normal text-[#75716B]'
            }`}
          >
            Notes
          </span>
        </button>

        {/* Data Tab */}
        <button
          type="button"
          onClick={() => onTabSelected('data')}
          data-testid="nav_data"
          className="flex-1 flex flex-col items-center justify-center py-2 h-full rounded-xl transition-all active:scale-95 group"
        >
          <Archive
            className={`w-5 h-5 transition-colors ${
              currentTab === 'data' ? 'text-[#1E1D1B]' : 'text-[#A39F98] group-hover:text-[#75716B]'
            }`}
          />
          <span
            className={`text-xs mt-1 transition-colors ${
              currentTab === 'data'
                ? 'font-semibold text-[#1E1D1B]'
                : 'font-normal text-[#75716B]'
            }`}
          >
            Data
          </span>
        </button>

        {/* Tasks Tab */}
        <button
          type="button"
          onClick={() => onTabSelected('tasks')}
          onContextMenu={e => {
            e.preventDefault();
            if (onTabLongPress) onTabLongPress('tasks');
          }}
          onTouchStart={() => handleTouchStart('tasks')}
          onTouchEnd={handleTouchEnd}
          data-testid="nav_tasks"
          className="flex-1 flex flex-col items-center justify-center py-2 h-full rounded-xl transition-all active:scale-95 group"
        >
          <CheckCircle2
            className={`w-5 h-5 transition-colors ${
              currentTab === 'tasks' ? 'text-[#1E1D1B]' : 'text-[#A39F98] group-hover:text-[#75716B]'
            }`}
          />
          <span
            className={`text-xs mt-1 transition-colors ${
              currentTab === 'tasks'
                ? 'font-semibold text-[#1E1D1B]'
                : 'font-normal text-[#75716B]'
            }`}
          >
            Tasks
          </span>
        </button>
      </div>
    </div>
  );
};
