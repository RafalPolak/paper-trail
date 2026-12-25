import { ApplicationStatus, PermitDocumentType, PermitType, Region } from '../api/models';
import { Tone } from './tone';

export const PERMIT_LABELS: Record<PermitType, string> = {
  NEW_BUILDING: 'New building',
  EXTENSION: 'Extension',
  RENOVATION: 'Renovation',
  DEMOLITION: 'Demolition',
};

export const REGION_LABELS: Record<Region, string> = {
  NORTH: 'North of the river',
  SOUTH: 'South of the river',
};

export const PERMIT_DOCUMENT_LABELS: Record<PermitDocumentType, string> = {
  SITE_PLAN: 'Site plan',
  FLOOR_PLAN: 'Floor plan',
  OWNERSHIP_PROOF: 'Proof of ownership',
  PHOTOS: 'Photos of the site',
  HERITAGE_STATEMENT: 'Heritage statement',
};

export const STATUS_LABELS: Record<ApplicationStatus, { label: string; tone: Tone }> = {
  DRAFT: { label: 'Draft', tone: 'neutral' },
  SUBMITTED: { label: 'Submitted', tone: 'neutral' },
  IN_DOCUMENT_CHECK: { label: 'Checking documents', tone: 'neutral' },
  AWAITING_DOCUMENTS: { label: 'Waiting for you', tone: 'attention' },
  IN_REVIEW: { label: 'In review', tone: 'neutral' },
  AWAITING_INSPECTION: { label: 'Inspection', tone: 'neutral' },
  AWAITING_REMEDIATION: { label: 'Waiting for you', tone: 'attention' },
  AWAITING_DECISION: { label: 'Ready to decide', tone: 'good' },
  REJECTED_INCOMPLETE: { label: 'Rejected', tone: 'bad' },
};
