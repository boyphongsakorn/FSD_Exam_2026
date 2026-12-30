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
      this.submitError = 'กรุณาเลือกสินค้าและกรอกจำนวนที่ถูกต้องตามสต็อกที่มี';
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
          ? 'ไม่สามารถโหลดรายการสินค้าได้ กรุณาตรวจสอบว่าเซิร์ฟเวอร์ทำงานอยู่แล้วลองอีกครั้ง'
          : 'สั่งซื้อสำเร็จ แต่ไม่สามารถอัปเดตสต็อกได้ กรุณาลองโหลดใหม่อีกครั้ง';
      }
    });
  }

  productName(productId: string): string {
    return this.products.find((product) => product.id === productId)?.name ?? productId;
  }

  private describeOrderError(error: HttpErrorResponse): string {
    switch (error.status) {
      case 0:
        return 'ไม่สามารถเชื่อมต่อเซิร์ฟเวอร์ได้ กรุณาตรวจสอบการเชื่อมต่อแล้วลองอีกครั้ง';
      case 400:
        return 'ข้อมูลคำสั่งซื้อไม่ถูกต้อง กรุณาตรวจสอบสินค้าและจำนวน';
      case 404:
        return 'ไม่พบสินค้าที่เลือก กรุณาโหลดรายการสินค้าใหม่';
      case 409:
        return 'สินค้ามีไม่พอสำหรับจำนวนที่สั่ง กรุณาลองใหม่';
      case 500:
        return 'เซิร์ฟเวอร์ไม่สามารถทำรายการได้ กรุณาลองใหม่ภายหลัง';
      default:
        return 'ไม่สามารถสั่งซื้อได้ กรุณาลองอีกครั้ง';
    }
  }
}
