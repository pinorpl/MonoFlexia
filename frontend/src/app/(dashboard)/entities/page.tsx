'use client';
import { Box, Typography, Button } from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import { useRouter } from 'next/navigation';
import { useEntities } from '@/hooks/useEntities';
import { useAuth } from '@/hooks/useAuth';
import EntityList from '@/components/entities/EntityList';

export default function EntitiesPage() {
  const { entities, isLoading, error } = useEntities();
  const { isAdmin } = useAuth();
  const router = useRouter();

  return (
    <Box>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 3 }}>
        <Typography variant="h4" fontWeight={700}>
          Entities
        </Typography>
        {isAdmin && (
          <Button
            variant="contained"
            startIcon={<AddIcon />}
            onClick={() => router.push('/entities/new')}
          >
            Create Entity
          </Button>
        )}
      </Box>

      <EntityList entities={entities} isLoading={isLoading} error={error} />
    </Box>
  );
}
