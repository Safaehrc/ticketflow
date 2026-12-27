export function hasRealmRole(realmAccess: unknown, requiredRole: string): boolean {
  if (typeof realmAccess !== 'object' || realmAccess === null || !('roles' in realmAccess)) {
    return false;
  }
  const roles: unknown = realmAccess.roles;
  return Array.isArray(roles) && roles.some((role: unknown) => role === requiredRole);
}
