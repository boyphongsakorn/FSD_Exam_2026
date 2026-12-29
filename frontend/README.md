# Ordering Frontend

Angular 15.2 application for the employee product ordering exam. See the root [README](../README.md) for full setup, Docker Compose, tests, and architecture notes.

## Scripts

```bash
npm ci
npm start          # ng serve with /api proxy to http://localhost:8080
npm run build      # production build to dist/frontend
npm test -- --watch=false --browsers=ChromeHeadless
```

Requires Node.js 18 (Angular 15 does not support Node 14).
