'use client';
import { useState } from 'react';
import {
  Box,
  Button,
  TextField,
  Alert,
  CircularProgress,
} from '@mui/material';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { api } from '@/lib/api';
import { HttpError } from '@/lib/api';
import type { EntityDefinition } from '@/lib/types';

const entitySchema = z.object({
  name: z.string().min(1, 'Name is required').max(100),
  description: z.string().max(500).optional(),
});

type EntityFormValues = z.infer<typeof entitySchema>;

interface EntityFormProps {
  onSuccess?: (entity: EntityDefinition) => void;
}

export default function EntityForm({ onSuccess }: EntityFormProps) {
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<EntityFormValues>({
    resolver: zodResolver(entitySchema),
  });

  async function onSubmit(values: EntityFormValues) {
    setError(null);
    setLoading(true);
    try {
      const entity = await api.post<EntityDefinition>('/dynamic/entities', values);
      reset();
      onSuccess?.(entity);
    } catch (err) {
      if (err instanceof HttpError) {
        setError(err.message);
      } else {
        setError('An unexpected error occurred.');
      }
    } finally {
      setLoading(false);
    }
  }

  return (
    <Box component="form" onSubmit={handleSubmit(onSubmit)} noValidate>
      {error && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {error}
        </Alert>
      )}

      <TextField
        label="Name"
        fullWidth
        margin="normal"
        autoFocus
        error={!!errors.name}
        helperText={errors.name?.message}
        {...register('name')}
      />

      <TextField
        label="Description"
        fullWidth
        margin="normal"
        multiline
        rows={3}
        error={!!errors.description}
        helperText={errors.description?.message}
        {...register('description')}
      />

      <Button
        type="submit"
        variant="contained"
        sx={{ mt: 2 }}
        disabled={loading}
        startIcon={loading ? <CircularProgress size={18} color="inherit" /> : null}
      >
        {loading ? 'Creating…' : 'Create Entity'}
      </Button>
    </Box>
  );
}
