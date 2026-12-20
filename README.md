# Horse Paint Puzzle

A grid puzzle where the horse slides until it reaches a wall or an obstacle, painting each tile it crosses. Paint every open tile to complete a level. The game includes timed play and a leaderboard.

## Run locally

You need Java 21, Node.js 22.12 or later, and PostgreSQL.

Create a PostgreSQL database named `tilt_puzzle_db`. Set `DB_USERNAME` and `DB_PASSWORD` in the backend terminal for your local database account.

Start the backend from the project root, where the `images/` and `levels/` folders are located.

```powershell
.\mvnw.cmd spring-boot:run
```

In a second terminal, start the React frontend from the project root.

```powershell
cd frontend
npm ci
npm run dev
```

Open [http://localhost:5173](http://localhost:5173). The API runs on port `8080`.
