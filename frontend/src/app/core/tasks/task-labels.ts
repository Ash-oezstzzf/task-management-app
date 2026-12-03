import { TaskItem, TaskStatus } from './task.model';

/** IN_PROGRESS -> "In Progress". */
export function label(value: string): string {
  return value.toLowerCase().replace('_', ' ').replace(/\b\w/g, character => character.toUpperCase());
}

/** The status a task moves to next; DONE reopens to TODO. */
export function nextStatus(status: TaskStatus): TaskStatus {
  switch (status) {
    case 'TODO':
      return 'IN_PROGRESS';
    case 'IN_PROGRESS':
      return 'DONE';
    default:
      return 'TODO';
  }
}

/** Up to two upper-case initials: "Ada Lovelace" -> "AL". */
export function initials(name: string): string {
  return name
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .map(part => part[0])
    .slice(0, 2)
    .join('')
    .toUpperCase();
}

/** The user's calendar date as yyyy-mm-dd. (toISOString() would give the UTC date, a day off around midnight.) */
export function localToday(now: Date = new Date()): string {
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

/** An unfinished task whose due date (ISO yyyy-mm-dd) is before today. */
export function isOverdue(task: TaskItem, today: string = localToday()): boolean {
  return !!task.dueDate && task.status !== 'DONE' && task.dueDate < today;
}
