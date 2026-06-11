import useSWR from 'swr';
import { api } from '@/lib/api';
import type { Page, DynamicRecord } from '@/lib/types';

export function useRecords(entityId: string | null, page = 0, size = 20) {
  const key = entityId ? `/dynamic/records/${entityId}?page=${page}&size=${size}` : null;
  const { data, error, isLoading, mutate } = useSWR<Page<DynamicRecord>>(
    key,
    () => api.get<Page<DynamicRecord>>(`/dynamic/records/${entityId}?page=${page}&size=${size}`)
  );
  return {
    records: data?.content ?? [],
    totalElements: data?.totalElements ?? 0,
    totalPages: data?.totalPages ?? 0,
    error,
    isLoading,
    mutate,
  };
}
