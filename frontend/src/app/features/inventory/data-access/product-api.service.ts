import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL, API_ENDPOINTS } from '../../../core/config/api.config';
import { Page, PageState, SortState } from '../../../core/models/page.model';
import { InventorySummary, Product, ProductSortField } from '../models/product.model';

@Injectable({ providedIn: 'root' })
export class ProductApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  getProducts(page: PageState, sort: SortState<ProductSortField>): Observable<Page<Product>> {
    const params = new HttpParams()
      .set('page', page.page)
      .set('size', page.size)
      .set('sortBy', sort.active)
      .set('direction', sort.direction);
    return this.http.get<Page<Product>>(this.baseUrl + API_ENDPOINTS.products, { params });
  }

  getSummary(): Observable<InventorySummary> {
    return this.http.get<InventorySummary>(this.baseUrl + API_ENDPOINTS.productsSummary);
  }
}
