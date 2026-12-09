import { randomBytes, pbkdf2Sync, createHmac, createHash } from 'node:crypto';

// PostgreSQL accepts a SCRAM verifier directly. Never place the plaintext password
// in SQL, command arguments, audit records or terminal output.
export function newCredential(username) {
  const password = randomBytes(32).toString('base64url');
  const salt = randomBytes(16);
  const iterations = 4096;
  const salted = pbkdf2Sync(password, salt, iterations, 32, 'sha256');
  const client = createHmac('sha256', salted).update('Client Key').digest();
  const stored = createHash('sha256').update(client).digest('base64');
  const server = createHmac('sha256', salted).update('Server Key').digest('base64');
  return { username, password, verifier: `SCRAM-SHA-256$${iterations}:${salt.toString('base64')}$${stored}:${server}` };
}
export function passwordSql(credential) {
  if (!['vampire','sethani','veerybird'].includes(credential.username)
      || !/^SCRAM-SHA-256\$4096:[A-Za-z0-9+/=]+\$[A-Za-z0-9+/=]+:[A-Za-z0-9+/=]+$/.test(credential.verifier)) {
    throw new Error('Invalid managed credential');
  }
  return `SET ROLE NONE; SET log_statement='none'; SET log_min_error_statement='panic'; SET log_parameter_max_length=0; ALTER ROLE "${credential.username}" LOGIN PASSWORD '${credential.verifier}';`;
}
