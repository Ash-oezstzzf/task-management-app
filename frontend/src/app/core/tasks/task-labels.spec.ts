import { describe, expect, it } from 'vitest';
import { initials, isOverdue, label, nextStatus } from './task-labels';
import { TaskItem } from './task.model';

const task = (overrides: Partial<TaskItem> = {}): TaskItem => ({
  id: 'a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d',
  title: 'Write release notes',
  description: null,
  assignee: 'Sample User',
  status: 'TODO',
  priority: 'MEDIUM',
  dueDate: null,
  canEdit: true,
  ...overrides
});

describe('task labels', () => {
  it('formats enum values for people', () => {
    expect(label('IN_PROGRESS')).toBe('In Progress');
    expect(label('HIGH')).toBe('High');
  });

  it('cycles TODO -> IN_PROGRESS -> DONE -> TODO', () => {
    expect(nextStatus('TODO')).toBe('IN_PROGRESS');
    expect(nextStatus('IN_PROGRESS')).toBe('DONE');
    expect(nextStatus('DONE')).toBe('TODO');
  });

  it('builds at most two initials and ignores extra spaces', () => {
    expect(initials('Ada Lovelace')).toBe('AL');
    expect(initials('  grace   brewster hopper ')).toBe('GB');
    expect(initials('Cher')).toBe('C');
  });

  it('flags only unfinished tasks that are past their due date', () => {
    expect(isOverdue(task({ dueDate: '2026-01-01', canEdit: true }), '2026-12-03')).toBe(true);
    expect(isOverdue(task({ dueDate: '2026-12-03', canEdit: true }), '2026-12-03')).toBe(false);
    expect(isOverdue(task({ dueDate: '2026-01-01', status: 'DONE' }), '2026-12-03')).toBe(false);
    expect(isOverdue(task({ dueDate: null, canEdit: true }), '2026-12-03')).toBe(false);
  });
});
