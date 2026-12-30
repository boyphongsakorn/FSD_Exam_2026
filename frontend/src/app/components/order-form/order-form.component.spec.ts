import { CommonModule } from '@angular/common';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ReactiveFormsModule } from '@angular/forms';

import { Product } from '../../models/product.model';
import { OrderFormComponent } from './order-form.component';

describe('OrderFormComponent', () => {
  let fixture: ComponentFixture<OrderFormComponent>;
  let component: OrderFormComponent;

  const monitor: Product = { id: 'P003', name: 'Monitor', price: 5500, stock: 5 };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CommonModule, ReactiveFormsModule],
      declarations: [OrderFormComponent]
    }).compileComponents();

    fixture = TestBed.createComponent(OrderFormComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  function selectProduct(product: Product): void {
    fixture.componentRef.setInput('selectedProduct', product);
    fixture.detectChanges();
  }

  it('calculates the estimated total from server price and quantity', () => {
    selectProduct(monitor);
    component.form.controls['quantity'].setValue(2);
    fixture.detectChanges();

    expect(component.estimatedTotal).toBe(11000);
    expect(fixture.nativeElement.textContent).toContain('11,000');
  });

  it('rejects blank, zero, decimal and over-stock quantities', () => {
    selectProduct(monitor);
    const quantity = component.form.controls['quantity'];

    for (const invalidValue of [null, 0, -1, 1.5, 6]) {
      quantity.setValue(invalidValue);
      expect(component.form.invalid).withContext(`value ${invalidValue}`).toBeTrue();
    }

    quantity.setValue(5);
    expect(component.form.valid).toBeTrue();
  });

  it('does not emit an order when the quantity is invalid', () => {
    selectProduct(monitor);
    const emitted: unknown[] = [];
    component.submitOrder.subscribe((request) => emitted.push(request));
    component.form.controls['quantity'].setValue(0);

    component.onSubmit();

    expect(emitted).toEqual([]);
  });

  it('emits a valid order request once', () => {
    selectProduct(monitor);
    const emitted: unknown[] = [];
    component.submitOrder.subscribe((request) => emitted.push(request));
    component.form.controls['quantity'].setValue(3);

    component.onSubmit();

    expect(emitted).toEqual([{ productId: 'P003', quantity: 3 }]);
  });

  it('disables the submit button while submitting', () => {
    selectProduct(monitor);
    component.form.controls['quantity'].setValue(1);
    fixture.componentRef.setInput('submitting', true);
    fixture.detectChanges();

    const button: HTMLButtonElement = fixture.nativeElement.querySelector('button[type="submit"]');
    expect(button.disabled).toBeTrue();
    expect(button.textContent).toContain('กำลังสั่งซื้อ');
  });
});
