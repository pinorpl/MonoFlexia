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
  TablePagination,
} from '@mui/material';
import type { DynamicRecord, AttributeDefinition } from '@/lib/types';

interface RecordTableProps {
  records: DynamicRecord[];
  attributes: AttributeDefinition[];
  isLoading: boolean;
  error: unknown;
  totalElements: number;
  page: number;
  rowsPerPage: number;
  onPageChange: (page: number) => void;
  onRowsPerPageChange: (rows: number) => void;
}

export default function RecordTable({
  records,
  attributes,
  isLoading,
  error,
  totalElements,
  page,
  rowsPerPage,
  onPageChange,
  onRowsPerPageChange,
}: RecordTableProps) {
  if (isLoading) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', padding: 32 }}>
        <CircularProgress />
      </div>
    );
  }

  if (error) {
    return <Alert severity="error">Failed to load records. Please try again.</Alert>;
  }

  if (records.length === 0) {
    return (
      <Typography color="text.secondary" sx={{ mt: 2 }}>
        No items yet.
      </Typography>
    );
  }

  return (
    <Paper>
      <TableContainer>
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell><strong>ID</strong></TableCell>
              {attributes.map((attr) => (
                <TableCell key={attr.id}>
                  <strong>{attr.attributeName}</strong>
                </TableCell>
              ))}
              <TableCell><strong>Created At</strong></TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {records.map((record) => (
              <TableRow key={record.id} hover>
                <TableCell sx={{ fontFamily: 'monospace', fontSize: 12 }}>
                  {record.id.substring(0, 8)}…
                </TableCell>
                {attributes.map((attr) => (
                  <TableCell key={attr.id}>
                    {String(record.properties[attr.attributeName] ?? '—')}
                  </TableCell>
                ))}
                <TableCell>{new Date(record.createdAt).toLocaleString()}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </TableContainer>
      <TablePagination
        component="div"
        count={totalElements}
        page={page}
        rowsPerPage={rowsPerPage}
        rowsPerPageOptions={[10, 20, 50]}
        onPageChange={(_, newPage) => onPageChange(newPage)}
        onRowsPerPageChange={(e) => {
          onRowsPerPageChange(parseInt(e.target.value, 10));
          onPageChange(0);
        }}
      />
    </Paper>
  );
}
