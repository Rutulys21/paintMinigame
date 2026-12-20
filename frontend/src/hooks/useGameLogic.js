import { useState, useCallback } from "react";
import { fetchLevel } from "../api/gameApi";

const DIRECTIONS = {
  ArrowUp: { dx: 0, dy: -1 },
  ArrowDown: { dx: 0, dy: 1 },
  ArrowLeft: { dx: -1, dy: 0 },
  ArrowRight: { dx: 1, dy: 0 },
};

export function useGameLogic() {
  const [levelData, setLevelData] = useState(null);
  const [playerPosition, setPlayerPosition] = useState(null);
  const [paintedCells, setPaintedCells] = useState(new Set());
  const [score, setScore] = useState(0);
  const [levelComplete, setLevelComplete] = useState(false);

  const cellKey = (x, y) => `${x},${y}`;

  const loadLevel = useCallback(async (levelNumber) => {
    const data = await fetchLevel(levelNumber);
    setLevelData(data);
    setPlayerPosition(data.startingPosition);

    const initialPainted = new Set([
      cellKey(data.startingPosition.x, data.startingPosition.y),
    ]);
    setPaintedCells(initialPainted);
    setLevelComplete(false);
  }, []);

  const nextLevel = useCallback(async () => {
    if (!levelData) return;

    await loadLevel(levelData.level + 1);
  }, [levelData, loadLevel]);

  const resetGame = useCallback(() => {
    setScore(0);
    setLevelData(null);
    setPlayerPosition(null);
    setPaintedCells(new Set());
    setLevelComplete(false);
  }, []);

  const addScore = useCallback((points) => {
    setScore((prev) => prev + points);
  }, []);

  const isObstacle = useCallback(
    (x, y) => {
      if (!levelData) return false;
      return levelData.obstacles.some(
        (obstacle) => obstacle.x === x && obstacle.y === y,
      );
    },
    [levelData],
  );

  const isInBounds = useCallback(
    (x, y) => {
      if (!levelData) return false;
      return x >= 0 && x < levelData.width && y >= 0 && y < levelData.height;
    },
    [levelData],
  );

  const movePlayer = useCallback(
    (direction) => {
      if (!levelData || !playerPosition || levelComplete) return;

      const { dx, dy } = DIRECTIONS[direction];
      let currentX = playerPosition.x;
      let currentY = playerPosition.y;

      // Tikriname KITĄ langelį (currentX+dx), ne dabartinį
      while (
        isInBounds(currentX + dx, currentY + dy) &&
        !isObstacle(currentX + dx, currentY + dy)
      ) {
        currentX += dx;
        currentY += dy;
      }

      // Jeigu atsitrenkė iš karto - pozicija nepasikeitė
      if (currentX === playerPosition.x && currentY === playerPosition.y) {
        return;
      }

      setPlayerPosition({ x: currentX, y: currentY });

      setPaintedCells((prev) => {
        const updated = new Set(prev);
        let paintX = playerPosition.x;
        let paintY = playerPosition.y;

        while (paintX !== currentX || paintY !== currentY) {
          paintX += dx;
          paintY += dy;
          updated.add(cellKey(paintX, paintY));
        }

        const totalCells = levelData.width * levelData.height;
        const obstacleCells = levelData.obstacles.length;
        if (updated.size === totalCells - obstacleCells) {
          setLevelComplete(true);
        }

        return updated;
      });
    },
    [levelData, playerPosition, levelComplete, isInBounds, isObstacle],
  );

  return {
    levelData,
    playerPosition,
    paintedCells,
    score,
    levelComplete,
    loadLevel,
    nextLevel,
    resetGame,
    movePlayer,
    cellKey,
    addScore,
  };
}
