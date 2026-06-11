'use client';
import { useState } from 'react';
import {
  Box,
  Button,
  TextField,
  MenuItem,
  FormControlLabel,
  Checkbox,
  Alert,
  CircularProgress,
} from '@mui/material';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { api } from '@/lib/api';
import { HttpError } from '@/lib/api';
import type { AttributeDefinition } from '@/lib/types';

const DATA_TYPES = ['STRING', 'NUMBER', 'BOOLEAN', 'DATE'] as const;

const attributeSchema = z.object({
  attributeName: z.string().min(1, 'Attribute name is required').max(100),
  dataType: z.enum(DATA_TYPES),
  required: z.boolean(),
});

type AttributeFormValues = z.infer<typeof attributeSchema>;

interface AttributeFormProps {
  entityId: string;
  onSuccess?: (attribute: AttributeDefinition) => void;
}

export default function AttributeForm({ entityId, onSuccess }: AttributeFormProps) {
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const {
    register,
    handleSubmit,
    control,
    reset,
    formState: { errors },
  } = useForm<AttributeFormValues>({
    resolver: zodResolver(attributeSchema),
    defaultValues: { dataType: 'STRING', required: false },
  });

  async function onSubmit(values: AttributeFormValues) {
    setError(null);
    setLoading(true);
    try {
      const attribute = await api.post<AttributeDefinition>(
        `/dynamic/entities/${entityId}/attributes`,
        values
      );
      reset();
      onSuccess?.(attribute);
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
        label="Attribute Name"
        fullWidth
        margin="normal"
        autoFocus
        error={!!errors.attributeName}
        helperText={errors.attributeName?.message}
        {...register('attributeName')}
      />

      <Controller
        name="dataType"
        control={control}
        render={({ field }) => (
          <TextField
            {...field}
            select
            label="Data Type"
            fullWidth
            margin="normal"
            error={!!errors.dataType}
            helperText={errors.dataType?.message}
          >
            {DATA_TYPES.map((type) => (
              <MenuItem key={type} value={type}>
                {type}
              </MenuItem>
            ))}
          </TextField>
        )}
      />

      <Controller
        name="required"
        control={control}
        render={({ field }) => (
          <FormControlLabel
            control={<Checkbox checked={field.value} onChange={field.onChange} />}
            label="Required"
          />
        )}
      />

      <Box sx={{ mt: 2 }}>
        <Button
          type="submit"
          variant="contained"
          disabled={loading}
          startIcon={loading ? <CircularProgress size={18} color="inherit" /> : null}
        >
          {loading ? 'Adding…' : 'Add Attribute'}
        </Button>
      </Box>
    </Box>
  );
}
