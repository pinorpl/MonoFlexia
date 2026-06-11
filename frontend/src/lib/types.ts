export interface AuthResponse {
  token: string;
  userId: string;
  username: string;
  email: string;
  roles: string[];
}

export interface EntityDefinition {
  id: string;
  name: string;
  description: string;
  attributes: AttributeDefinition[];
  createdAt: string;
}

export interface AttributeDefinition {
  id: string;
  attributeName: string;
  dataType: 'STRING' | 'NUMBER' | 'BOOLEAN' | 'DATE';
  required: boolean;
}

export interface DynamicRecord {
  id: string;
  entityId: string;
  coreRecordId: string | null;
  properties: Record<string, unknown>;
  createdAt: string;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface ApiError {
  status: number;
  message: string;
}
