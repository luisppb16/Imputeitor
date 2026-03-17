export type SystemRole = 'ADMIN' | 'USER';

export type ApiResponse<T> = {
  success: boolean;
  message?: string;
  data: T;
};

export type UserDto = {
  id: string;
  employeeNumber: string;
  email: string;
  firstName?: string;
  lastName?: string;
  fullName: string;
  systemRole: SystemRole;
  firstLogin: boolean;
  active: boolean;
};

export type LoginResponse = {
  token: string;
  user: UserDto;
  firstLogin: boolean;
};

export type ProjectDto = {
  id: string;
  code: string;
  name: string;
  description?: string;
  active: boolean;
  weeklyTargetHoursOverride?: number;
};

export type EntryLine = {
  projectId: string;
  entryDate: string;
  hours: number;
  notes?: string;
};

export type ValidationWarning = {
  type: string;
  date: string;
  totalHours: number;
  limitHours: number;
  message: string;
};

export type TimeEntryDto = {
  id: string;
  userId: string;
  projectId: string;
  entryDate: string;
  hours: number;
  notes?: string;
};

export type SaveEntriesResponse = {
  saved: TimeEntryDto[];
  warnings: ValidationWarning[];
};

