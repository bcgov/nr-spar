import axios from 'axios';

import api from './api';
import { PageResponse, PaginationInfoType, SearchRequest } from '../types/SearchTypes';

/** Calls a standard `POST /api/{resource}/search` endpoint. */
export const postSearch = <T>(
  url: string,
  request: SearchRequest
): Promise<PageResponse<T>> => (
  api.post(url, request).then((res): PageResponse<T> => res.data)
);

/** Flattens the standard page envelope into the shape the search tables use. */
export const toPaginatedResult = <T>(
  page: PageResponse<T>
): { content: T[] } & PaginationInfoType => ({
  content: page.content,
  totalElements: page.page.totalElements,
  totalPages: page.page.totalPages,
  pageNumber: page.page.number,
  pageSize: page.page.size
});

/**
 * The message to show for a failed search: the server's explanation (the
 * `detail` of a 400 problem response) when there is one.
 */
export const searchErrorMessage = (error: unknown): string | undefined => {
  if (axios.isAxiosError(error)) {
    const detail = error.response?.data?.detail;
    if (typeof detail === 'string' && detail) return detail;
  }
  return error instanceof Error && error.message ? error.message : undefined;
};
