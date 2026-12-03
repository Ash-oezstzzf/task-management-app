export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'DONE';
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH';

export interface TaskItem {
  id: string;
  title: string;
  description: string | null;
  assignee: string;
  status: TaskStatus;
  priority: TaskPriority;
  dueDate: string | null;
  /** True when the signed-in user created the task (or is an admin): only then may it be edited or deleted. */
  canEdit: boolean;
}

export type NewTask = Omit<TaskItem, 'id' | 'canEdit'>;

export type StatusFilter = 'ALL' | TaskStatus;

export const TASK_STATUSES: readonly TaskStatus[] = ['TODO', 'IN_PROGRESS', 'DONE'];

/** Field limits shared with the API's validation rules. */
export const TASK_LIMITS = { title: 140, description: 500, assignee: 100 } as const;
