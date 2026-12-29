import { AbstractControl, ValidationErrors } from '@angular/forms';

/** Accepts only whole numbers greater than zero. Empty values are left to Validators.required. */
export function positiveIntegerValidator(control: AbstractControl): ValidationErrors | null {
  const value = control.value;
  if (value === null || value === undefined || value === '') {
    return null;
  }
  const numberValue = Number(value);
  if (!Number.isFinite(numberValue) || !Number.isInteger(numberValue) || numberValue <= 0) {
    return { positiveInteger: true };
  }
  return null;
}
