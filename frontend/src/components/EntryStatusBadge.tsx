/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import type {TimeEntryStatus} from '../types';
import {TIME_ENTRY_STATUS_LABELS} from '../utils';

const tones: Record<TimeEntryStatus, string> = {
    PENDING: 'is-warning',
    APPROVED: 'is-success',
    REJECTED: 'is-danger',
    CLOSED: 'is-muted',
};

export function EntryStatusBadge({status}: Readonly<{ status: TimeEntryStatus }>) {
    return <span className={`status-pill ${tones[status]}`}>{TIME_ENTRY_STATUS_LABELS[status]}</span>;
}
