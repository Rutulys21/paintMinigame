export const IMAGES_BASE_URL = import.meta.env.VITE_API_BASE_URL
  ? `${import.meta.env.VITE_API_BASE_URL}/api/images`
  : "http://localhost:8080/api/images";

export function getImageUrl(imageName) {
  return `${IMAGES_BASE_URL}/${imageName}`;
}
