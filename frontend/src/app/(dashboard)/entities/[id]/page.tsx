'use client';
import { useState } from 'react';
import {
  Box,
  Typography,
  Button,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Paper,
  Chip,
  CircularProgress,
  Alert,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import TableChartIcon from '@mui/icons-material/TableChart';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import { useRouter } from 'next/navigation';
import { useEntity } from '@/hooks/useEntities';
import { useAuth } from '@/hooks/useAuth';
import AttributeForm from '@/components/entities/AttributeForm';
import type { AttributeDefinition } from '@/lib/types';

interface PageProps {
  params: { id: string };
}

export default function EntityDetailPage({ params }: PageProps) {
  const { entity, isLoading, error, mutate } = useEntity(params.id);
  const { isAdmin } = useAuth();
  const router = useRouter();
  const [dialogOpen, setDialogOpen] = useState(false);

  if (isLoading) {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', p: 4 }}>
        <CircularProgress />
      </Box>
    );
  }

  if (error || !entity) {
    return <Alert severity="error">Failed to load entity. Please try again.</Alert>;
  }

  function handleAttributeSuccess(_attribute: AttributeDefinition) {
    setDialogOpen(false);
    void mutate();
  }

  return (
    <Box>
      <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mb: 1 }}>
        <Button
          startIcon={<ArrowBackIcon />}
          onClick={() => router.push('/entities')}
          size="small"
        >
          Entities
        </Button>
      </Box>

      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', mb: 3 }}>
        <Box>
          <Typography variant="h4" fontWeight={700}>
            {entity.name}
          </Typography>
          <Typography variant="body1" color="text.secondary">
            {entity.description}
          </Typography>
          <Typography variant="caption" color="text.secondary">
            Created: {new Date(entity.createdAt).toLocaleString()}
          </Typography>
        </Box>
        <Button
          variant="outlined"
          startIcon={<TableChartIcon />}
          onClick={() => router.push(`/records/${entity.id}`)}
        >
          View Records
        </Button>
      </Box>

      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 2 }}>
        <Typography variant="h6">Attributes</Typography>
        {isAdmin && (
          <Button
            variant="contained"
            size="small"
            startIcon={<AddIcon />}
            onClick={() => setDialogOpen(true)}
          >
            Add Attribute
          </Button>
        )}
      </Box>

      {entity.attributes.length === 0 ? (
        <Typography color="text.secondary">No items yet.</Typography>
      ) : (
        <TableContainer component={Paper}>
          <Table>
            <TableHead>
              <TableRow>
                <TableCell><strong>Name</strong></TableCell>
                <TableCell><strong>Data Type</strong></TableCell>
                <TableCell><strong>Required</strong></TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {entity.attributes.map((attr) => (
                <TableRow key={attr.id}>
                  <TableCell>{attr.attributeName}</TableCell>
                  <TableCell>
                    <Chip label={attr.dataType} size="small" />
                  </TableCell>
                  <TableCell>
                    {attr.required ? (
                      <Chip label="Yes" size="small" color="primary" />
                    ) : (
                      <Chip label="No" size="small" variant="outlined" />
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>Add Attribute</DialogTitle>
        <DialogContent>
          <AttributeForm entityId={entity.id} onSuccess={handleAttributeSuccess} />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDialogOpen(false)}>Cancel</Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
