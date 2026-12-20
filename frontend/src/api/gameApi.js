import axios from "axios";

const API_BASE_URL = "http://localhost:8080/api";

export const fetchLevel = async (levelNumber) => {
  const response = await axios.get(`${API_BASE_URL}/game/level/${levelNumber}`);
  return response.data;
};

export const submitHighscore = async (highscoreData) => {
  const response = await axios.post(
    `${API_BASE_URL}/highscores`,
    highscoreData,
  );
  return response.data;
};

export const fetchTopHighscores = async () => {
  const response = await axios.get(`${API_BASE_URL}/highscores/top`);
  return response.data;
};
