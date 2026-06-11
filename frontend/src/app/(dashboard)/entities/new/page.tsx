'use client';
import { Box, Typography, Alert } from '@mui/material';
import { useRouter } from 'next/navigation';
import { useAuth } from '@/hooks/useAuth';
import EntityForm from '@/components/entities/EntityForm';
import type { EntityDefinition } from '@/lib/types';

export default function NewEntityPage() {
  const { isAdmin, loading } = useAuth();
  const router = useRouter();

  if (loading) return null;

  if (!isAdmin) {
    return (
      <Box>
        <Alert severity="error">You do not have permission to create entities.</Alert>
      </Box>
    );
  }

  function handleSuccess(entity: EntityDefinition) {
    router.push(`/entities/${entity.id}`);
  }

  return (
    <Box maxWidth={600}>
      <Typography variant="h4" gutterBottom fontWeight={700}>
        Create Entity
      </Typography>
      <EntityForm onSuccess={handleSuccess} />
    </Box>
  );
}
