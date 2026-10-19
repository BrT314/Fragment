// Port of com.example.util.DateUtils

export const DateUtils = {
  formatNoteDate(timestamp: number): string {
    const now = new Date();
    const noteDate = new Date(timestamp);

    const isToday =
      now.getFullYear() === noteDate.getFullYear() &&
      now.getMonth() === noteDate.getMonth() &&
      now.getDate() === noteDate.getDate();

    const yesterday = new Date(now);
    yesterday.setDate(yesterday.getDate() - 1);
    const isYesterday =
      yesterday.getFullYear() === noteDate.getFullYear() &&
      yesterday.getMonth() === noteDate.getMonth() &&
      yesterday.getDate() === noteDate.getDate();

    const hours = String(noteDate.getHours()).padStart(2, '0');
    const minutes = String(noteDate.getMinutes()).padStart(2, '0');
    const timeStr = `${hours}:${minutes}`;

    if (isToday) return `Today, ${timeStr}`;
    if (isYesterday) return `Yesterday, ${timeStr}`;

    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    if (now.getFullYear() === noteDate.getFullYear()) {
      return `${months[noteDate.getMonth()]} ${noteDate.getDate()}`;
    }

    return `${noteDate.getFullYear()}/${noteDate.getMonth() + 1}/${noteDate.getDate()}`;
  },

  formatDetailedDateTime(timestamp: number): string {
    const d = new Date(timestamp);
    const months = [
      'January', 'February', 'March', 'April', 'May', 'June',
      'July', 'August', 'September', 'October', 'November', 'December'
    ];
    const month = months[d.getMonth()];
    const date = d.getDate();
    const year = d.getFullYear();
    const hours = String(d.getHours()).padStart(2, '0');
    const minutes = String(d.getMinutes()).padStart(2, '0');
    return `${month} ${date}, ${year} · ${hours}:${minutes}`;
  },

  formatDueDate(timestamp: number): string {
    const d = new Date(timestamp);
    const months = [
      'January', 'February', 'March', 'April', 'May', 'June',
      'July', 'August', 'September', 'October', 'November', 'December'
    ];
    return `${months[d.getMonth()]} ${d.getDate()}, ${d.getFullYear()}`;
  },

  formatDueTime(timestamp: number): string {
    const d = new Date(timestamp);
    const hours = String(d.getHours()).padStart(2, '0');
    const minutes = String(d.getMinutes()).padStart(2, '0');
    return `${hours}:${minutes}`;
  },

  formatCardDue(dueTimestamp?: number | null, legacyDueDate?: string | null): string | null {
    if (dueTimestamp === null) return null;
    if (!dueTimestamp) return legacyDueDate?.trim() || null;

    const now = new Date();
    const due = new Date(dueTimestamp);

    const isToday =
      now.getFullYear() === due.getFullYear() &&
      now.getMonth() === due.getMonth() &&
      now.getDate() === due.getDate();

    const tomorrow = new Date(now);
    tomorrow.setDate(tomorrow.getDate() + 1);
    const isTomorrow =
      tomorrow.getFullYear() === due.getFullYear() &&
      tomorrow.getMonth() === due.getMonth() &&
      tomorrow.getDate() === due.getDate();

    const hours = String(due.getHours()).padStart(2, '0');
    const minutes = String(due.getMinutes()).padStart(2, '0');
    const timeStr = `${hours}:${minutes}`;

    if (isToday) return `Today, ${timeStr}`;
    if (isTomorrow) return `Tomorrow, ${timeStr}`;

    const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    if (now.getFullYear() === due.getFullYear()) {
      return `${months[due.getMonth()]} ${due.getDate()} · ${timeStr}`;
    }

    return `${months[due.getMonth()]} ${due.getDate()}, ${due.getFullYear()} · ${timeStr}`;
  },

  formatRelativeToNow(timestamp: number, now: number = Date.now()): string {
    const delta = timestamp - now;
    if (delta <= 0) return 'now';

    const totalMinutes = Math.floor(delta / 60000);
    const days = Math.floor(totalMinutes / (60 * 24));
    const hours = Math.floor((totalMinutes % (60 * 24)) / 60);
    const minutes = totalMinutes % 60;

    if (days > 0) {
      return hours > 0 ? `in ${days} d ${hours} h` : `in ${days} d`;
    }
    if (hours > 0) {
      return minutes > 0 ? `in ${hours} h ${minutes} min` : `in ${hours} h`;
    }
    if (minutes > 0) {
      return `in ${minutes} min`;
    }
    return 'in less than a minute';
  }
};
