import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { TASK_LIMITS, TaskPriority } from '../../core/tasks/task.model';
import { TaskStore } from '../../core/tasks/task.store';
import { DialogFocusDirective } from '../../shared/dialog-focus.directive';

/** Rejects values that are only whitespace (the API trims and requires content). */
export function notBlank(control: AbstractControl): ValidationErrors | null {
  return typeof control.value === 'string' && control.value.length > 0 && control.value.trim().length === 0 ? { blank: true } : null;
}

@Component({
  selector: 'app-task-form-dialog',
  imports: [ReactiveFormsModule, DialogFocusDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './task-form.dialog.html'
})
export class TaskFormDialog {
  private readonly store = inject(TaskStore);

  readonly closed = output<void>();
  readonly saving = signal(false);
  readonly saveError = signal<string | null>(null);
  readonly limits = TASK_LIMITS;

  readonly form = new FormGroup({
    title: new FormControl('', { nonNullable: true, validators: [Validators.required, notBlank, Validators.maxLength(TASK_LIMITS.title)] }),
    description: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(TASK_LIMITS.description)] }),
    assignee: new FormControl('', { nonNullable: true, validators: [Validators.required, notBlank, Validators.maxLength(TASK_LIMITS.assignee)] }),
    priority: new FormControl<TaskPriority>('MEDIUM', { nonNullable: true }),
    dueDate: new FormControl('', { nonNullable: true })
  });

  fieldError(name: 'title' | 'assignee' | 'description'): string | null {
    const control = this.form.controls[name];
    if (!control.touched || control.valid) return null;
    if (control.hasError('required') || control.hasError('blank')) return name === 'title' ? 'Give the task a title.' : 'Name who will do this task.';
    if (control.hasError('maxlength')) return `Use at most ${TASK_LIMITS[name]} characters.`;
    return 'Check this field.';
  }

  async save(): Promise<void> {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    if (this.saving()) return;
    this.saving.set(true);
    this.saveError.set(null);
    const value = this.form.getRawValue();
    const saved = await this.store.create({
      title: value.title.trim(),
      description: value.description.trim() || null,
      assignee: value.assignee.trim(),
      priority: value.priority,
      status: 'TODO',
      dueDate: value.dueDate || null
    });
    this.saving.set(false);
    if (saved) this.closed.emit();
    else this.saveError.set('Task could not be saved. Please retry.');
  }
}
