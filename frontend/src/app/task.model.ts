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
}
export type NewTask = Omit<TaskItem, 'id'>;
