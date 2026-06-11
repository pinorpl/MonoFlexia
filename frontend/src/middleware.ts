import { NextRequest, NextResponse } from 'next/server';

// Middleware only handles static routing — auth is enforced client-side via AuthGuard
// and on the backend via JWT validation on every API request.
export function middleware(_request: NextRequest) {
  return NextResponse.next();
}

export const config = {
  matcher: ['/((?!_next/static|_next/image|favicon.ico).*)'],
};
