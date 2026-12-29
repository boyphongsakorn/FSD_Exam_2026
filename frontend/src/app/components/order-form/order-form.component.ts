import { Component, EventEmitter, Input, OnChanges, Output, SimpleChanges } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';

import { CreateOrderRequest } from '../../models/order.model';
import { Product } from '../../models/product.model';
import { positiveIntegerValidator } from './positive-integer.validator';

@Component({
  selector: 'app-order-form',
  templateUrl: './order-form.component.html',
  styleUrls: ['./order-form.component.css']
})
export class OrderFormComponent implements OnChanges {
  @Input() selectedProduct: Product | null = null;
  @Input() submitting = false;
  @Input() resetToken = 0;
  @Output() submitOrder = new EventEmitter<CreateOrderRequest>();

  readonly form: FormGroup;
  submitted = false;

  constructor(formBuilder: FormBuilder) {
    this.form = formBuilder.group({
      quantity: [null as number | null]
    });
    this.applyValidators();
    this.updateDisabledState();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['selectedProduct']) {
      if (!changes['selectedProduct'].firstChange) {
        this.submitted = false;
      }
      this.applyValidators();
    }

    if (changes['selectedProduct'] || changes['submitting']) {
      this.updateDisabledState();
    }

    if (changes['resetToken'] && !changes['resetToken'].firstChange) {
      this.form.reset({ quantity: null });
      this.submitted = false;
    }
  }

  get quantityError(): string | null {
    const control = this.form.controls['quantity'];
    if (!control.errors || !(control.touched || control.dirty || this.submitted)) {
      return null;
    }
    if (control.errors['required']) {
      return 'Enter a quantity.';
    }
    if (control.errors['positiveInteger']) {
      return 'Quantity must be a whole number greater than 0.';
    }
    if (control.errors['max']) {
      return `Only ${this.selectedProduct?.stock ?? 0} item(s) in stock.`;
    }
    return 'Invalid quantity.';
  }

  get estimatedTotal(): number {
    const product = this.selectedProduct;
    const quantity = this.normalizedQuantity;
    if (!product || quantity === null) {
      return 0;
    }
    return product.price * quantity;
  }

  get canSubmit(): boolean {
    return !!this.selectedProduct && !this.submitting && this.form.valid;
  }

  onSubmit(): void {
    this.submitted = true;
    this.form.markAllAsTouched();

    const product = this.selectedProduct;
    const quantity = this.normalizedQuantity;
    if (!product || this.submitting || this.form.invalid || quantity === null || quantity > product.stock) {
      this.form.controls['quantity'].updateValueAndValidity();
      return;
    }

    this.submitOrder.emit({ productId: product.id, quantity });
  }

  private get normalizedQuantity(): number | null {
    const raw = this.form.controls['quantity'].value;
    if (raw === null || raw === undefined || raw === '') {
      return null;
    }
    const value = Number(raw);
    return Number.isFinite(value) && Number.isInteger(value) && value > 0 ? value : null;
  }

  private updateDisabledState(): void {
    const control = this.form.controls['quantity'];
    const shouldDisable = this.submitting || !this.selectedProduct;
    if (shouldDisable && control.enabled) {
      control.disable({ emitEvent: false });
    } else if (!shouldDisable && control.disabled) {
      control.enable({ emitEvent: false });
    }
  }

  private applyValidators(): void {
    const control = this.form.controls['quantity'];
    const validators = [Validators.required, positiveIntegerValidator];
    if (this.selectedProduct) {
      validators.push(Validators.max(this.selectedProduct.stock));
    }
    control.setValidators(validators);
    control.updateValueAndValidity({ emitEvent: false });
  }
}
