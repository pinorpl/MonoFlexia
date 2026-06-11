'use client';
import { Box, Typography, Card, CardContent, Button, Grid, CircularProgress } from '@mui/material';
import StorageIcon from '@mui/icons-material/Storage';
import TableChartIcon from '@mui/icons-material/TableChart';
import { useRouter } from 'next/navigation';
import { useEntities } from '@/hooks/useEntities';

export default function DashboardPage() {
  const { entities, isLoading } = useEntities();
  const router = useRouter();

  return (
    <Box>
      <Typography variant="h4" gutterBottom fontWeight={700}>
        Dashboard
      </Typography>
      <Typography variant="body1" color="text.secondary" gutterBottom>
        Welcome to MonoFlexia CMS admin panel.
      </Typography>

      <Grid container spacing={3} sx={{ mt: 2 }}>
        <Grid item xs={12} sm={6} md={4}>
          <Card>
            <CardContent>
              <Box sx={{ display: 'flex', alignItems: 'center', gap: 2, mb: 2 }}>
                <StorageIcon color="primary" fontSize="large" />
                <Typography variant="h6">Entities</Typography>
              </Box>
              {isLoading ? (
                <CircularProgress size={24} />
              ) : (
                <Typography variant="h3" fontWeight={700}>
                  {entities.length}
                </Typography>
              )}
              <Typography variant="body2" color="text.secondary">
                Defined entity types
              </Typography>
              <Button
                variant="outlined"
                sx={{ mt: 2 }}
                startIcon={<StorageIcon />}
                onClick={() => router.push('/entities')}
              >
                Manage Entities
              </Button>
            </CardContent>
          </Card>
        </Grid>

        <Grid item xs={12} sm={6} md={4}>
          <Card>
            <CardContent>
              <Box sx={{ display: 'flex', alignItems: 'center', gap: 2, mb: 2 }}>
                <TableChartIcon color="secondary" fontSize="large" />
                <Typography variant="h6">Records</Typography>
              </Box>
              <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
                Browse and manage records for each entity type.
              </Typography>
              <Button
                variant="outlined"
                color="secondary"
                sx={{ mt: 2 }}
                startIcon={<TableChartIcon />}
                onClick={() => router.push('/entities')}
              >
                View Records
              </Button>
            </CardContent>
          </Card>
        </Grid>
      </Grid>
    </Box>
  );
}
