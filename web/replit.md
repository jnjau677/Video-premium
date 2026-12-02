# Video Player Application

## Overview

This is a full-stack video streaming application built with React, Express, and TypeScript. The application provides a custom video player with advanced features including playlist management, keyboard shortcuts, customizable playback controls, and a responsive UI built with Radix UI components and Tailwind CSS.

## User Preferences

Preferred communication style: Simple, everyday language.

## System Architecture

### Frontend Architecture

**Technology Stack**: React 18 with TypeScript, using Vite as the build tool and development server.

**UI Framework**: The application uses a comprehensive design system built on Radix UI primitives with Tailwind CSS for styling. The theme is customizable via a JSON configuration file, supporting both light and dark modes with a "professional" variant.

**State Management**: React Query (@tanstack/react-query) is used for server state management, handling data fetching, caching, and synchronization. The query client is configured with custom fetch functions and infinity stale time for optimal caching.

**Routing**: Wouter is used as a lightweight client-side routing solution, with a simple route structure (Home page and 404 fallback).

**Component Architecture**: The application follows a modular component structure with:
- Shared UI components in `client/src/components/ui/` (40+ reusable components)
- Feature-specific components in `client/src/components/VideoPlayer/`
- Custom hooks for business logic (`useVideoPlayer`, `useToast`, `useIsMobile`)

**Video Player Features**: The custom video player includes:
- Play/pause, seek, volume controls
- Progress bar with preview on hover
- Playback speed control
- Fullscreen support
- Keyboard shortcuts
- Playlist with autoplay
- Buffering indicators
- Video metadata display (views, likes, channel info)

### Backend Architecture

**Server Framework**: Express.js running on Node.js with TypeScript, using ES modules.

**API Structure**: RESTful API with routes prefixed by `/api`:
- `GET /api/videos` - Retrieve all videos
- `GET /api/videos/:id` - Retrieve single video by ID
- `GET /api/videos/:filename` - Serve video files

**Development vs Production**: The server uses conditional setup:
- Development: Vite middleware for HMR and dev server
- Production: Serves static files from `dist/public`

**Logging**: Custom middleware logs API requests with method, path, status, duration, and truncated response body.

**Error Handling**: Centralized error handling middleware catches errors and returns standardized JSON error responses.

### Data Storage

**ORM**: Drizzle ORM is used for database interactions with PostgreSQL dialect configuration.

**Schema Design**: Two main tables defined:
- `videos`: Stores video metadata (title, description, sources, poster, thumbnail, duration, views, likes, dislikes, channel, upload date)
- `users`: Stores user authentication data (username, password)

**Video Sources**: Supports multiple video formats via JSONB field storing array of source objects with URL and MIME type.

**Storage Abstraction**: An `IStorage` interface provides abstraction layer with both in-memory (`MemStorage`) and database implementations. The in-memory storage is initialized with sample video data for development.

**Database Configuration**: 
- Connection string from `DATABASE_URL` environment variable
- Migrations stored in `./migrations` directory
- Schema defined in `./shared/schema.ts`
- Neon Database serverless driver for PostgreSQL connection

### External Dependencies

**Database**: 
- PostgreSQL (via Neon Database serverless driver `@neondatabase/serverless`)
- Drizzle ORM for type-safe database queries
- Schema validation with Drizzle-Zod integration

**UI Libraries**:
- Radix UI (30+ primitive components for accessible UI)
- Tailwind CSS for utility-first styling
- Material Symbols font for icons
- React Hook Form with Zod resolvers for form validation

**Development Tools**:
- Vite with React plugin for fast development
- TypeScript for type safety
- ESBuild for production builds
- TSX for TypeScript execution in development

**Utilities**:
- date-fns for date manipulation
- clsx and tailwind-merge for conditional classnames
- cmdk for command palette functionality
- wouter for routing

**Replit-Specific**:
- `@replit/vite-plugin-shadcn-theme-json` for theme configuration
- `@replit/vite-plugin-runtime-error-modal` for error overlays
- `@replit/vite-plugin-cartographer` for development mapping (conditional)

**Session Management**: connect-pg-simple for PostgreSQL-backed session storage (dependency present but not fully implemented in current codebase).