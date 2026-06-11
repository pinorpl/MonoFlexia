'use client';
import { useState } from 'react';
import {
  Box,
  Typography,
  Button,
  CircularProgress,
  Alert,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import { useRouter } from 'next/navigation';
import { useEntity } from '@/hooks/useEntities';
import { useRecords } from '@/hooks/useRecords';
import { useAuth } from '@/hooks/useAuth';
import RecordTable from '@/components/records/RecordTable';
import DynamicRecordForm from '@/components/records/DynamicRecordForm';
import type { DynamicRecord } from '@/lib/types';

interface PageProps {
  params: { entityId: string };
}

export default function RecordsPage({ params }: PageProps) {
  const { entityId } = params;
  const { entity, isLoading: entityLoading, error: entityError } = useEntity(entityId);
  const [page, setPage] = useState(0);
  const [rowsPerPage, setRowsPerPage] = useState(20);
  const { records, totalElements, isLoading: recordsLoading, error: recordsError, mutate } =
    useRecords(entityId, page, rowsPerPage);
  const { isAdmin } = useAuth();
  const router = useRouter();
  const [dialogOpen, setDialogOpen] = useState(false);

  if (entityLoading) {
    return (
      <Box sx={{ display: 'flex', justifyContent: 'center', p: 4 }}>
        <CircularProgress />
      </Box>
    );
  }

  if (entityError || !entity) {
    return <Alert severity="error">Failed to load entity definition.</Alert>;
  }

  function handleRecordSuccess(_record: DynamicRecord) {
    setDialogOpen(false);
    void mutate();
  }

  return (
    <Box>
      <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mb: 1 }}>
        <Button
          startIcon={<ArrowBackIcon />}
          onClick={() => router.push(`/entities/${entityId}`)}
          size="small"
        >
          {entity.name}
        </Button>
      </Box>

      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 3 }}>
        <Typography variant="h4" fontWeight={700}>
          Records — {entity.name}
        </Typography>
        {isAdmin && (
          <Button
            variant="contained"
            startIcon={<AddIcon />}
            onClick={() => setDialogOpen(true)}
          >
            Create Record
          </Button>
        )}
      </Box>

      <RecordTable
        records={records}
        attributes={entity.attributes}
        isLoading={recordsLoading}
        error={recordsError}
        totalElements={totalElements}
        page={page}
        rowsPerPage={rowsPerPage}
        onPageChange={setPage}
        onRowsPerPageChange={setRowsPerPage}
      />

      <Dialog open={dialogOpen} onClose={() => setDialogOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>Create Record</DialogTitle>
        <DialogContent>
          <DynamicRecordForm
            entityId={entityId}
            attributes={entity.attributes}
            onSuccess={handleRecordSuccess}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDialogOpen(false)}>Cancel</Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
