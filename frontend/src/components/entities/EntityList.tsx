'use client';
import {
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Paper,
  Typography,
  CircularProgress,
  Alert,
  Chip,
} from '@mui/material';
import { useRouter } from 'next/navigation';
import type { EntityDefinition } from '@/lib/types';

interface EntityListProps {
  entities: EntityDefinition[];
  isLoading: boolean;
  error: unknown;
}

export default function EntityList({ entities, isLoading, error }: EntityListProps) {
  const router = useRouter();

  if (isLoading) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', padding: 32 }}>
        <CircularProgress />
      </div>
    );
  }

  if (error) {
    return (
      <Alert severity="error">
        Failed to load entities. Please try again.
      </Alert>
    );
  }

  if (entities.length === 0) {
    return (
      <Typography color="text.secondary" sx={{ mt: 2 }}>
        No items yet.
      </Typography>
    );
  }

  return (
    <TableContainer component={Paper}>
      <Table>
        <TableHead>
          <TableRow>
            <TableCell><strong>Name</strong></TableCell>
            <TableCell><strong>Description</strong></TableCell>
            <TableCell><strong>Attributes</strong></TableCell>
            <TableCell><strong>Created At</strong></TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {entities.map((entity) => (
            <TableRow
              key={entity.id}
              hover
              sx={{ cursor: 'pointer' }}
              onClick={() => router.push(`/entities/${entity.id}`)}
            >
              <TableCell>{entity.name}</TableCell>
              <TableCell>{entity.description}</TableCell>
              <TableCell>
                <Chip label={entity.attributes.length} size="small" />
              </TableCell>
              <TableCell>{new Date(entity.createdAt).toLocaleDateString()}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </TableContainer>
  );
}
