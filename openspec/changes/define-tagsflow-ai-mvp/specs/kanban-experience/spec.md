## ADDED Requirements

### Requirement: Configured MVP columns
The system MUST render kanban columns for backlog, todo, in_progress, blocked, review, and done. The column definitions MUST be configuration-driven so future column changes do not require rewriting board logic.

#### Scenario: Render kanban columns
- **WHEN** a user opens a kanban view
- **THEN** the system renders the configured MVP columns in order

### Requirement: Interactive project kanban
The system MUST provide an interactive project kanban that supports drag and drop status changes and task creation within the active project.

#### Scenario: Drag task between project columns
- **WHEN** a user drags a task to a different project kanban column
- **THEN** the task status updates to the destination column status
- **THEN** the change persists locally

#### Scenario: Create task from project kanban
- **WHEN** a user creates a task from the project kanban
- **THEN** the task is created in the active project

### Requirement: Global kanban status-only overview
The system MUST provide a global kanban overview of tasks across all projects. The global kanban MUST support project filtering and status-only drag-and-drop for existing tasks. It MUST NOT allow task creation, full task editing, task deletion, member or tag mutation, or subtask CRUD from the global board.

#### Scenario: Filter global kanban by project
- **WHEN** a user selects a project filter in the global kanban
- **THEN** the board shows tasks for the selected project
- **THEN** the board does not expose task creation

#### Scenario: Move an existing task between global columns
- **WHEN** a user drags an existing task to a different configured global kanban column
- **THEN** the system updates only that task's status through the existing task status update path
- **THEN** the task appears in the destination column after query-backed data updates

#### Scenario: Keep same-column and invalid drops read-only
- **WHEN** a user drops a task in its original column, cancels the drag, or provides no valid destination
- **THEN** the system sends no status mutation
- **THEN** the task remains in its previous query-backed column

#### Scenario: Confirm completion with pending subtasks
- **WHEN** a user drags a task to the `done` column while it has pending subtasks
- **THEN** the system opens the shared pending-subtask confirmation dialog
- **THEN** no status mutation is sent until the user confirms

#### Scenario: Inspect a task from the global board
- **WHEN** a user clicks a task card outside an explicit project or task navigation control
- **THEN** the system opens a read-only task detail dialog without leaving the global kanban
- **THEN** the dialog does not expose full editing, deletion, member or tag mutation, or subtask CRUD controls
- **THEN** the dialog may provide explicit navigation to the existing task editing surface
