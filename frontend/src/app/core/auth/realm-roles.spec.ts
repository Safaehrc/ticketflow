import { hasRealmRole } from './realm-roles';

describe('hasRealmRole', () => {
  const realmAccess = { roles: ['CLIENT', 'ORGANIZER'] };

  it('recognizes an exact realm role', () => {
    expect(hasRealmRole(realmAccess, 'CLIENT')).toBe(true);
    expect(hasRealmRole(realmAccess, 'ORGANIZER')).toBe(true);
  });

  it('does not grant a role that is absent or malformed', () => {
    expect(hasRealmRole(realmAccess, 'ADMIN')).toBe(false);
    expect(hasRealmRole(null, 'ADMIN')).toBe(false);
    expect(hasRealmRole({ roles: 'ADMIN' }, 'ADMIN')).toBe(false);
  });
});
