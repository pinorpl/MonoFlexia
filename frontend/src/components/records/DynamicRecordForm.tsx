'use client';
import { useState, useMemo } from 'react';
import {
  Box,
  Button,
  TextField,
  FormControlLabel,
  Checkbox,
  Alert,
  CircularProgress,
  Typography,
} from '@mui/material';
import { useForm, Controller } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { api } from '@/lib/api';
import { HttpError } from '@/lib/api';
import type { AttributeDefinition, DynamicRecord } from '@/lib/types';

interface DynamicRecordFormProps {
  entityId: string;
  attributes: AttributeDefinition[];
  onSuccess?: (record: DynamicRecord) => void;
}

function buildZodSchema(attributes: AttributeDefinition[]) {
  const shape: Record<string, z.ZodTypeAny> = {};
  for (const attr of attributes) {
    let fieldSchema: z.ZodTypeAny;
    switch (attr.dataType) {
      case 'NUMBER':
        fieldSchema = attr.required
          ? z.coerce.number({ required_error: `${attr.attributeName} is required` })
          : z.coerce.number().optional();
        break;
      case 'BOOLEAN':
        fieldSchema = z.boolean().optional();
        break;
      case 'DATE':
        fieldSchema = attr.required
          ? z.string().min(1, `${attr.attributeName} is required`)
          : z.string().optional();
        break;
      default:
        fieldSchema = attr.required
          ? z.string().min(1, `${attr.attributeName} is required`)
          : z.string().optional();
    }
    shape[attr.attributeName] = fieldSchema;
  }
  return z.object(shape);
}

export default function DynamicRecordForm({
  entityId,
  attributes,
  onSuccess,
}: DynamicRecordFormProps) {
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const schema = useMemo(() => buildZodSchema(attributes), [attributes]);

  const {
    register,
    handleSubmit,
    control,
    reset,
    formState: { errors },
  } = useForm({
    resolver: zodResolver(schema),
  });

  async function onSubmit(values: Record<string, unknown>) {
    setError(null);
    setLoading(true);
    try {
      const record = await api.post<DynamicRecord>('/dynamic/records', {
        entityId,
        properties: values,
      });
      reset();
      onSuccess?.(record);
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

  if (attributes.length === 0) {
    return (
      <Typography color="text.secondary">
        This entity has no attributes defined. Add attributes first.
      </Typography>
    );
  }

  return (
    <Box component="form" onSubmit={handleSubmit(onSubmit as Parameters<typeof handleSubmit>[0])} noValidate>
      {error && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {error}
        </Alert>
      )}

      {attributes.map((attr) => {
        const fieldError = (errors as Record<string, { message?: string }>)[attr.attributeName];

        if (attr.dataType === 'BOOLEAN') {
          return (
            <Controller
              key={attr.attributeName}
              name={attr.attributeName}
              control={control}
              defaultValue={false}
              render={({ field }) => (
                <FormControlLabel
                  control={
                    <Checkbox
                      checked={!!field.value}
                      onChange={(e) => field.onChange(e.target.checked)}
                    />
                  }
                  label={attr.attributeName + (attr.required ? ' *' : '')}
                  sx={{ display: 'block', mt: 1 }}
                />
              )}
            />
          );
        }

        return (
          <TextField
            key={attr.attributeName}
            label={attr.attributeName + (attr.required ? ' *' : '')}
            type={attr.dataType === 'NUMBER' ? 'number' : attr.dataType === 'DATE' ? 'date' : 'text'}
            fullWidth
            margin="normal"
            InputLabelProps={attr.dataType === 'DATE' ? { shrink: true } : undefined}
            error={!!fieldError}
            helperText={fieldError?.message}
            {...register(attr.attributeName)}
          />
        );
      })}

      <Button
        type="submit"
        variant="contained"
        sx={{ mt: 2 }}
        disabled={loading}
        startIcon={loading ? <CircularProgress size={18} color="inherit" /> : null}
      >
        {loading ? 'Saving…' : 'Create Record'}
      </Button>
    </Box>
  );
}
