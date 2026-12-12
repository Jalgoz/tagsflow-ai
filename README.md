<div align="center">
  <img alt="TagsFlow AI Logo" src="frontend/public/favicon.svg" width="100" />
  <h1>TagsFlow AI</h1>
  <p><strong>An AI-powered project management application built for individual developers, freelancers, and small technical teams.</strong></p>
</div>

---

## 🚀 What is TagsFlow AI?

TagsFlow AI is a modern project management tool that combines traditional productivity features with powerful AI assistance. It helps you plan, track, and execute your technical projects more efficiently. 

This application provides a comprehensive suite of tools, including project dashboards, global task views, and Kanban boards. What sets it apart is its **AI Insights** engine, which can automatically generate subtasks, suggest task priorities, and provide actionable project summaries with risk assessments.

> [!NOTE]
> The current application stores business data in browser Local Storage. Backend Phase 2 is specified in OpenSpec and awaits implementation.

## ✨ Key Features

- **Project Management**: Create projects with defined scopes, objectives, and deadlines.
- **Task & Subtask Tracking**: Break down work into tasks, checklists, and one-level-deep subtasks.
- **Kanban Boards**: Visualize your workflow with Project-specific Kanban boards and a Global Overview Kanban.
- **AI-Powered Assistance**:
  - **AI Project Planner**: Get top-level task suggestions based on your project description.
  - **AI Subtask Generator**: Automatically generate subtasks for complex tasks.
  - **AI Priority Suggestion**: Let AI analyze your task context and suggest the best priority level.
  - **AI Project Summary**: Generate an executive summary of your project, including risks and next steps.
- **Local Simulated Members**: Assign local "members" to tasks and projects.
- **Privacy-First (for now)**: All data lives safely in your browser. You can export and import backups as JSON files.

## 🏗️ Architecture

TagsFlow AI is a monorepo. The frontend uses Ports and Adapters so its local repositories can be replaced with HTTP adapters in later Cloud phases.

| Path | Responsibility |
| --- | --- |
| `frontend/` | React app, assets, tests, and npm build |
| `backend/` | Backend instructions and future Java project |
| `openspec/` | Shared configuration, product contract, active changes, and archives |
| `docs/` | Repository migration, deployment notes, and [Agentic Engineering Harness guide](docs/ai-workflow.md) |
| `.github/workflows/` | Frontend CI, backend CI, harness CI, and standalone Pages deployment |
| `AGENTS.md` | Root and component-level governance instructions (`frontend/AGENTS.md`, `backend/AGENTS.md`) |
| `.agents/` & `.harness/` | Shared skills, 11-agent harness contracts, engineering standards, knowledge, learnings, and evals ([quick reference](.harness/README.md)) |

### Tech Stack
- Frontend framework and build use React 19.2.6, TypeScript 6.0.3, and Vite 8.0.13, as pinned in the lockfile.
- Routing uses React Router 7.15.1.
- **State Management**:
  - TanStack Query (Server State & Async orchestration)
  - Zustand (Global UI State)
- Styling uses Tailwind CSS 4.3.0.
- **Forms & Validation**: React Hook Form + Zod
- **Drag & Drop**: dnd-kit
- **Charts & Visualization**: Recharts
- **Testing**: Vitest + React Testing Library

### Layers
1. **Presentation Layer**: UI components, pages, forms, and Kanban boards.
2. **Application Layer**: Use cases and orchestration logic (Query/Mutation hooks).
3. **Domain Layer**: Core business rules, entities, and port interfaces.
4. **Infrastructure Layer**: Implementations of ports (e.g., Local Storage repositories, Groq AI Provider).

The planned backend uses Java 17, Maven Wrapper, a Spring Boot modular monolith, PostgreSQL 18.x, Flyway, and Keycloak. The [Phase 2 proposal](openspec/changes/establish-backend-foundation/proposal.md) records target versions and the compatibility checks. The [Cloud design](openspec/changes/define-tagsflow-ai-cloud-mvp/design.md) describes the future same-origin frontend and API, Keycloak's authentication origin, and single-region deployment. Hosting selection is scheduled for Phase 13.

## ⚙️ How to Setup & Run

### Prerequisites
- Node.js 22.22.1 and npm match CI.
- OpenSpec CLI 2.3.0 for specification validation. Install it with `npm install -g @fission-ai/openspec@2.3.0`.
- Java 17 and Docker (required for upcoming Phase 2+ backend work: Maven Wrapper builds, local PostgreSQL 18.x / Keycloak via Docker Compose, and PostgreSQL Testcontainers).

### Installation

1. **Clone the repository:**
   ```bash
   git clone https://github.com/Jalgoz/tagsflow-ai.git
   cd tagsflow-ai/frontend
   ```

2. **Install dependencies:**
   ```bash
   npm ci
   ```

3. **Start the development server:**
   ```bash
   npm run dev
   ```

4. **Open the app:**
   Open your browser and navigate to `http://localhost:5173`.

Run `npm run lint`, `npm run test`, and `npm run build` from `frontend/`. Run `openspec validate --all --strict` from the repository root. Backend CI currently validates the specifications and will run Maven Wrapper verification once `backend/pom.xml` exists.

### OpenSpec in Codex and Antigravity

Open the monorepo root in either agent. Both use the versioned skills in `.agents/skills/` and the same root `openspec/` workspace. In Codex, use `$openspec` or select a specific OpenSpec skill. In Antigravity, use `/openspec` or `/openspec-propose`. Reload the workspace after updating the skills.

To validate with the same version as CI without a global install, run `npx --yes --package @fission-ai/openspec@2.3.0 openspec validate --all --strict` from the root.

## 🌿 Branches and deployment

- `main` is the full-stack development line. Frontend and backend CI run independently according to file paths.
- `standalone` keeps the frontend at the branch root. Its GitHub Actions deployment publishes the [standalone demo](https://jalgoz.github.io/tagsflow-ai/). Run npm commands from the root when working on that branch.
- For a manual Pages deploy, select the standalone deployment workflow in Actions and choose `standalone`. See the [maintenance notes](docs/monorepo.md) for the deployment policy and migration history.

## 🤖 Configuring the AI (Groq API Key)

To unlock the AI features, you need to configure a Groq API Key. 

1. Go to the [Groq Console](https://console.groq.com/keys) and generate a new API Key.
2. In the TagsFlow AI app, navigate to **Settings** from the sidebar.
3. Scroll down to the **AI Configuration** section.
4. Paste your Groq API Key into the input field and click **Save**.
5. You can use the **Test Connection** button to ensure the key is working.
6. Select a model from the available Groq models.

> [!IMPORTANT]
> The standalone frontend stores your Groq API key in browser Local Storage, uses it for requests to Groq, and excludes it from exported data backups.

## 📖 How to Use the App

1. **Onboarding**: When you first launch the app, you can choose to "Start Empty" or "Load Demo Data" to explore a pre-populated workspace.
2. **Create a Project**: Go to the Projects tab and create a new project. Define its objective and scope.
3. **AI Planning**: Once the project is created, head to the **AI Insights** tab inside the project to generate a task plan automatically.
4. **Manage Tasks**: Add tasks, assign them to members, create checklists, and use the AI Subtask Generator to break them down further.
5. **Kanban Boards**: Use the Project Kanban to drag and drop tasks across columns (`Backlog`, `To Do`, `In Progress`, `Blocked`, `Review`, `Done`).
6. **Global Overview**: Check the `/kanban` or `/tasks` routes to see an aggregated view of all your ongoing projects.

---
*Built with ❤️ for modern technical teams.*
