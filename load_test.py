import requests

results = {"8081": 0, "8085": 0}

for i in range(100):
    r = requests.get("http://localhost:8081/api/users/1")  # your gateway or calling service
    if "8081" in r.text:
        results["8081"] += 1
    elif "8085" in r.text:
        results["8085"] += 1

print(results)