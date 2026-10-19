import React from 'react';
import { AlertTriangle, Bell, Clock, CheckCircle2 } from 'lucide-react';
import { ReminderHealth } from '../types';
import { DateUtils } from '../utils/dateUtils';

interface ReminderHealthBannerProps {
  health: ReminderHealth;
  nextReminderAt: number | null;
  onReviewClick: () => void;
  onFixClick?: () => void;
}

export const ReminderHealthBanner: React.FC<ReminderHealthBannerProps> = ({
  health,
  nextReminderAt,
  onReviewClick,
  onFixClick
}) => {
  if (!health.needsAttention) return null;

  const handleFix = (e: React.MouseEvent) => {
    e.stopPropagation();
    if (onFixClick) {
      onFixClick();
    } else {
      onReviewClick();
    }
  };

  return (
    <div
      data-testid="reminder_health_banner"
      onClick={onReviewClick}
      className="p-3.5 bg-[#FDF4E7] border border-[#F09F33]/45 rounded-2xl mb-3 text-left transition-all shadow-xs cursor-pointer"
    >
      <div className="flex items-center gap-2 mb-1.5 text-[#C77A1A]">
        <AlertTriangle className="w-4 h-4 shrink-0" />
        <span className="text-sm font-semibold">Reminders may be late or silent</span>
      </div>

      <div className="space-y-0.5 text-xs text-[#75716B] pl-6 leading-relaxed mb-2">
        {!health.notificationsEnabled && (
          <p>• Notifications are turned off for Fragments</p>
        )}
        {health.channelBlocked && (
          <p>• The "Task Reminders" notification channel is muted</p>
        )}
        {health.batteryRestricted && (
          <p>• Battery optimisation can freeze reminders in the background</p>
        )}
      </div>

      <div className="flex items-center justify-between pt-1">
        <span className="text-xs text-[#A39F98]">
          {nextReminderAt
            ? `Next reminder ${DateUtils.formatRelativeToNow(nextReminderAt)}`
            : 'No reminder is currently armed'}
        </span>
        <span
          onClick={handleFix}
          data-testid="reminder_health_fix_button"
          className="text-xs font-semibold text-[#C77A1A] hover:underline px-1 py-0.5"
        >
          Fix now
        </span>
      </div>
    </div>
  );
};

interface ReminderReliabilityNoticeProps {
  health: ReminderHealth;
  hasScheduledTime: boolean;
  onReviewClick: () => void;
}

export const ReminderReliabilityNotice: React.FC<ReminderReliabilityNoticeProps> = ({
  health,
  hasScheduledTime,
  onReviewClick
}) => {
  if (!hasScheduledTime) {
    return (
      <div
        data-testid="reminder_missing_time_notice"
        className="mt-2 p-2.5 bg-[#FDF4E7] border border-[#F09F33]/40 rounded-xl text-xs text-[#C77A1A] leading-normal"
      >
        No future date & time set - add one (or a custom repeat) or no reminder will fire.
      </div>
    );
  }

  if (!health.needsAttention) return null;

  return (
    <div
      onClick={onReviewClick}
      data-testid="reminder_reliability_notice"
      className="mt-2 p-2.5 bg-[#FDF4E7] border border-[#F09F33]/40 rounded-xl flex items-center gap-2 text-xs text-[#C77A1A] cursor-pointer hover:opacity-90 transition-opacity"
    >
      <AlertTriangle className="w-4 h-4 shrink-0 text-[#C77A1A]" />
      <span className="flex-1">
        {!health.notificationsEnabled
          ? 'Notifications are off for Fragments - click to enable them.'
          : 'Reminder settings need review.'}
      </span>
    </div>
  );
};

interface ReminderHealthModalProps {
  isOpen: boolean;
  health: ReminderHealth;
  nextReminderAt: number | null;
  onDismiss: () => void;
  onRequestPermission: () => Promise<void>;
}

export const ReminderHealthModal: React.FC<ReminderHealthModalProps> = ({
  isOpen,
  health,
  nextReminderAt,
  onDismiss,
  onRequestPermission
}) => {
  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs transition-opacity animate-in fade-in duration-200">
      <div
        className="w-full max-w-sm bg-white rounded-3xl p-5 shadow-2xl border border-[#EAE7E1] animate-in zoom-in-95 duration-200"
        data-testid="reminder_health_dialog"
      >
        <h2 className="text-base font-semibold text-[#1E1D1B] mb-4">Reminder reliability</h2>

        <div className="space-y-4 text-left">
          {/* Notifications item */}
          <div className="flex items-start gap-3">
            <Bell className={`w-5 h-5 shrink-0 mt-0.5 ${health.notificationsEnabled ? 'text-[#A39F98]' : 'text-[#C77A1A]'}`} />
            <div className="flex-1">
              <div className="flex items-center gap-1.5">
                <span className="text-sm font-medium text-[#1E1D1B]">Browser Notifications</span>
                {health.notificationsEnabled && (
                  <CheckCircle2 className="w-4 h-4 text-[#F09F33]" />
                )}
              </div>
              <p className="text-xs text-[#75716B] leading-relaxed mt-0.5">
                {health.notificationsEnabled
                  ? 'Enabled - alerts will pop up when scheduled.'
                  : 'Turned off. No reminder can be displayed until this is enabled.'}
              </p>
            </div>
            {!health.notificationsEnabled && (
              <button
                type="button"
                onClick={onRequestPermission}
                className="text-xs font-semibold text-[#C77A1A] hover:underline px-1 py-0.5 shrink-0"
              >
                Enable
              </button>
            )}
          </div>

          {/* Exact Timing */}
          <div className="flex items-start gap-3">
            <Clock className="w-5 h-5 shrink-0 mt-0.5 text-[#A39F98]" />
            <div className="flex-1">
              <div className="flex items-center gap-1.5">
                <span className="text-sm font-medium text-[#1E1D1B]">Background Watcher</span>
                <CheckCircle2 className="w-4 h-4 text-[#F09F33]" />
              </div>
              <p className="text-xs text-[#75716B] leading-relaxed mt-0.5">
                Active in this browser tab. Plays a quiet chime and banner alert.
              </p>
            </div>
          </div>

          <div className="border-t border-[#EFECE6] pt-3">
            <p className="text-xs font-semibold text-[#75716B] mb-1">Next armed reminder</p>
            <p className="text-xs text-[#1E1D1B] leading-normal">
              {nextReminderAt
                ? `${DateUtils.formatDetailedDateTime(nextReminderAt)} (${DateUtils.formatRelativeToNow(nextReminderAt)})`
                : 'Nothing scheduled. Reminders only arm for tasks with the alarm switch on and a future date & time.'}
            </p>
          </div>
        </div>

        <div className="mt-5 flex justify-end">
          <button
            type="button"
            onClick={onDismiss}
            data-testid="reminder_health_close_button"
            className="px-4 py-1.5 text-sm font-semibold text-[#F09F33] hover:text-[#C77A1A] transition-colors"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};
