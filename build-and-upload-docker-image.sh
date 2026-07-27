IMAGE_TAG=$1
docker login -u solutiondev -p Thffntus1!

docker buildx build --no-cache --platform linux/amd64 -t alcheradev/indoor-backend:$IMAGE_TAG --load .

docker push alcheradev/indoor-backend:$IMAGE_TAG