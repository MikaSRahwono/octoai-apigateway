#!/bin/zsh
# Script to build Docker image and push to Docker Hub

# Set your Docker Hub username and image name
DOCKER_USERNAME="mikasuryof"
IMAGE_NAME="octoai-apigateway"
TAG="latest"

# Build the Docker image
docker build --no-cache -t $DOCKER_USERNAME/$IMAGE_NAME:$TAG .

# Log in to Docker Hub
echo "Logging in to Docker Hub..."
docker login

# Push the image to Docker Hub
docker push $DOCKER_USERNAME/$IMAGE_NAME:$TAG

echo "Docker image pushed to Docker Hub: $DOCKER_USERNAME/$IMAGE_NAME:$TAG"
