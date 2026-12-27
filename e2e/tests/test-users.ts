import { randomUUID } from 'node:crypto';

const KEYCLOAK = process.env['KEYCLOAK_URL'] ?? 'http://localhost:8180';

// Both come from compose.yaml. Without them, these are the public defaults from .env.example.
const ADMIN_PASSWORD = process.env['KEYCLOAK_ADMIN_PASSWORD'] ?? 'admin';

/** All demo users have the same one. */
export const DEMO_PASSWORD = process.env['DEMO_PASSWORD'] ?? 'demo';

/**
 * Creates an applicant in the local Keycloak, with the same password as the demo users. Journeys that
 * use up an applicant need a fresh one each time, so that they can run again on the same database.
 */
export async function createApplicant(
  firstName: string,
  emailDomain = 'paper-trail.example',
): Promise<string> {
  const username = `${firstName}-${randomUUID().slice(0, 8)}`.toLowerCase();
  const token = await adminToken();
  const users = `${KEYCLOAK}/admin/realms/paper-trail/users`;

  const created = await call(users, token, 'POST', {
    username,
    firstName,
    lastName: username,
    email: `${username}@${emailDomain}`,
    emailVerified: true,
    enabled: true,
    credentials: [{ type: 'password', value: DEMO_PASSWORD, temporary: false }],
  });
  const role = await call(`${KEYCLOAK}/admin/realms/paper-trail/roles/APPLICANT`, token, 'GET');
  const userId = created.headers.get('location')?.split('/').pop();
  await call(`${users}/${userId}/role-mappings/realm`, token, 'POST', [await role.json()]);
  return username;
}

/** Signs in as the administrator of the local Keycloak. */
async function adminToken(): Promise<string> {
  const response = await fetch(`${KEYCLOAK}/realms/master/protocol/openid-connect/token`, {
    method: 'POST',
    body: new URLSearchParams({
      grant_type: 'password',
      client_id: 'admin-cli',
      username: 'admin',
      password: ADMIN_PASSWORD,
    }),
  });
  const { access_token } = (await response.json()) as { access_token: string };
  return access_token;
}

/** Calls Keycloak's admin API, and stops the test right away if that doesn't work. */
async function call(url: string, token: string, method: string, body?: unknown): Promise<Response> {
  const response = await fetch(url, {
    method,
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined,
  });
  if (!response.ok) {
    throw new Error(`${method} ${url} failed with ${response.status}: ${await response.text()}`);
  }
  return response;
}
