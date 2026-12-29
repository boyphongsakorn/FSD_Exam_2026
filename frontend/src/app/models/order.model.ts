export interface CreateOrderRequest {
  productId: string;
  quantity: number;
}

export interface OrderResponse {
  orderId: number;
  productId: string;
  quantity: number;
  totalAmount: number;
}
