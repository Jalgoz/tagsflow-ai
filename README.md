<div align="center">
  <img alt="TagsFlow AI Logo" src="public/favicon.ico" width="100" />
  <h1>TagsFlow AI</h1>
  <p><strong>An AI-powered project management application built for individual developers, freelancers, and small technical teams.</strong></p>
</div>

---

## 🚀 What is TagsFlow AI?

TagsFlow AI is a modern project management tool that combines traditional productivity features with powerful AI assistance. It helps you plan, track, and execute your technical projects more efficiently. 

This application provides a comprehensive suite of tools, including project dashboards, global task views, and Kanban boards. What sets it apart is its **AI Insights** engine, which can automatically generate subtasks, suggest task priorities, and provide actionable project summaries with risk assessments.

> [!NOTE]
> **Frontend MVP Version**  
> This is currently the frontend-only MVP version of the application. All business data is stored locally in your browser (Local Storage). A backend will be added in the future to complete the application, enabling cloud sync, real authentication, and multi-user collaboration!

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

TagsFlow AI is built using a modern **Ports and Adapters (Hexagonal)** frontend architecture to ensure a smooth transition when the backend is introduced.

### Tech Stack
- **Framework**: React 18 + TypeScript + Vite
- **Routing**: React Router v6
- **State Management**:
  - TanStack Query (Server State & Async orchestration)
  - Zustand (Global UI State)
- **Styling**: Tailwind CSS + Lucide Icons
- **Forms & Validation**: React Hook Form + Zod
- **Drag & Drop**: dnd-kit

### Layers
1. **Presentation Layer**: UI components, pages, forms, and Kanban boards.
2. **Application Layer**: Use cases and orchestration logic (Query/Mutation hooks).
3. **Domain Layer**: Core business rules, entities, and port interfaces.
4. **Infrastructure Layer**: Implementations of ports (e.g., Local Storage repositories, Groq AI Provider).

## ⚙️ How to Setup & Run

### Prerequisites
- [Node.js](https://nodejs.org/) (v18 or higher recommended)
- `npm` or `yarn`

### Installation

1. **Clone the repository:**
   ```bash
   git clone <repository-url>
   cd tagsflow-ai
   ```

2. **Install dependencies:**
   ```bash
   npm install
   ```

3. **Start the development server:**
   ```bash
   npm run dev
   ```

4. **Open the app:**
   Open your browser and navigate to `http://localhost:5173`.

## 🤖 Configuring the AI (Groq API Key)

To unlock the AI features, you need to configure a Groq API Key. 

1. Go to the [Groq Console](https://console.groq.com/keys) and generate a new API Key.
2. In the TagsFlow AI app, navigate to **Settings** from the sidebar.
3. Scroll down to the **AI Configuration** section.
4. Paste your Groq API Key into the input field and click **Save**.
5. You can use the **Test Connection** button to ensure the key is working.
6. Select your preferred Groq model (e.g., `llama3-70b-8192` or `mixtral-8x7b-32768`).

> [!IMPORTANT]
> Your Groq API key is stored securely in your browser's Local Storage. It is **never** sent anywhere other than directly to the Groq API, and it is excluded when you export your app data backups.

## 📖 How to Use the App

1. **Onboarding**: When you first launch the app, you can choose to "Start Empty" or "Load Demo Data" to explore a pre-populated workspace.
2. **Create a Project**: Go to the Projects tab and create a new project. Define its objective and scope.
3. **AI Planning**: Once the project is created, head to the **AI Insights** tab inside the project to generate a task plan automatically.
4. **Manage Tasks**: Add tasks, assign them to members, create checklists, and use the AI Subtask Generator to break them down further.
5. **Kanban Boards**: Use the Project Kanban to drag and drop tasks across columns (`Backlog`, `To Do`, `In Progress`, `Blocked`, `Review`, `Done`).
6. **Global Overview**: Check the `/kanban` or `/tasks` routes to see an aggregated view of all your ongoing projects.

---
*Built with ❤️ for modern technical teams.*
