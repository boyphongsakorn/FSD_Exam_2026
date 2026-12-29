import { Component, EventEmitter, Input, Output } from '@angular/core';

import { Product } from '../../models/product.model';

@Component({
  selector: 'app-product-list',
  templateUrl: './product-list.component.html',
  styleUrls: ['./product-list.component.css']
})
export class ProductListComponent {
  @Input() products: Product[] = [];
  @Input() selectedProductId: string | null = null;
  @Input() disabled = false;
  @Output() productSelected = new EventEmitter<string>();

  selectProduct(product: Product): void {
    if (this.disabled || product.stock <= 0) {
      return;
    }
    this.productSelected.emit(product.id);
  }

  trackByProductId(_index: number, product: Product): string {
    return product.id;
  }
}
