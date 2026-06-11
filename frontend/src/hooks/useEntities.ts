import useSWR from 'swr';
import { api } from '@/lib/api';
import type { EntityDefinition } from '@/lib/types';

export function useEntities() {
  const { data, error, isLoading, mutate } = useSWR<EntityDefinition[]>(
    '/dynamic/entities',
    () => api.get<EntityDefinition[]>('/dynamic/entities')
  );
  return { entities: data ?? [], error, isLoading, mutate };
}

export function useEntity(id: string | null) {
  const { data, error, isLoading, mutate } = useSWR<EntityDefinition>(
    id ? `/dynamic/entities/${id}` : null,
    () => api.get<EntityDefinition>(`/dynamic/entities/${id}`)
  );
  return { entity: data ?? null, error, isLoading, mutate };
}
