import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';

import { CreateOrderRequest, OrderResponse } from '../../models/order.model';
import { Product } from '../../models/product.model';
import { OrderService } from '../../services/order.service';
import { ProductService } from '../../services/product.service';

@Component({
  selector: 'app-order-page',
  templateUrl: './order-page.component.html',
  styleUrls: ['./order-page.component.css']
})
export class OrderPageComponent implements OnInit {
  products: Product[] = [];
  selectedProductId: string | null = null;
  loading = false;
  loadError: string | null = null;
  submitting = false;
  submitError: string | null = null;
  lastOrder: OrderResponse | null = null;
  resetToken = 0;

  constructor(
    private readonly productService: ProductService,
    private readonly orderService: OrderService
  ) {}

  ngOnInit(): void {
    this.loadProducts(true);
  }

  get selectedProduct(): Product | null {
    return this.products.find((product) => product.id === this.selectedProductId) ?? null;
  }

  onProductSelected(productId: string): void {
    if (this.submitting) {
      return;
    }
    this.selectedProductId = productId;
    this.submitError = null;
    this.lastOrder = null;
  }

  onPlaceOrder(request: CreateOrderRequest): void {
    if (this.submitting) {
      return;
    }

    const product = this.selectedProduct;
    if (
      !product ||
      product.id !== request.productId ||
      !Number.isInteger(request.quantity) ||
      request.quantity <= 0 ||
      request.quantity > product.stock
    ) {
      this.submitError = 'Please select a product and enter a valid quantity within available stock.';
      return;
    }

    this.submitting = true;
    this.submitError = null;
    this.lastOrder = null;

    this.orderService.createOrder(request).subscribe({
      next: (order) => {
        this.submitting = false;
        this.lastOrder = order;
        this.resetToken += 1;
        this.loadProducts(false);
      },
      error: (error: HttpErrorResponse) => {
        this.submitting = false;
        this.submitError = this.describeOrderError(error);
      }
    });
  }

  loadProducts(initial: boolean): void {
    if (initial) {
      this.loading = true;
    }
    this.loadError = null;

    this.productService.getProducts().subscribe({
      next: (products) => {
        this.products = products;
        this.loading = false;
        const selected = products.find((product) => product.id === this.selectedProductId);
        if (this.selectedProductId && (!selected || selected.stock <= 0)) {
          this.selectedProductId = null;
        }
      },
      error: () => {
        this.loading = false;
        this.loadError = this.products.length === 0
          ? 'Unable to load products. Please check that the backend is running and try again.'
          : 'Your order was placed, but stock could not be refreshed. Please retry.';
      }
    });
  }

  productName(productId: string): string {
    return this.products.find((product) => product.id === productId)?.name ?? productId;
  }

  private describeOrderError(error: HttpErrorResponse): string {
    const serverDetail = error.error?.detail || error.error?.message;
    if (typeof serverDetail === 'string' && serverDetail.trim().length > 0) {
      return serverDetail;
    }
    switch (error.status) {
      case 0:
        return 'Cannot reach the server. Check your connection and try again.';
      case 400:
        return 'The order request is invalid. Check the selected product and quantity.';
      case 404:
        return 'The selected product no longer exists. Refresh the product list.';
      case 409:
        return 'Not enough stock for the requested quantity. Refresh and try again.';
      case 500:
        return 'The server could not complete the order. Please try again later.';
      default:
        return 'Could not place the order. Please try again.';
    }
  }
}
