# Lab 4: Kubernetes Services, Storage, Configuration & RBAC

Nov 20, 2026 · @stefan

In Lab 3 you deployed applications declaratively, scaled replicas, and observed self-healing and rolling updates. In this lab, you move beyond standalone workloads to build production-ready Kubernetes networking, storage, configuration, and access control. You will expose Pods reliably using ClusterIP and NodePort Services, share temporary data across containers with emptyDir, persist state across Pod recreations using PersistentVolumes and PersistentVolumeClaims, decouple configuration and credentials with ConfigMaps and Secrets, and enforce least-privilege API access using ServiceAccounts and RBAC. Every step follows a slide from Courses 6, 7, and 8.

At the end you will be able to expose multi-replica applications internally and externally, distinguish between ephemeral (emptyDir) and persistent (PV / PVC / StorageClass) storage lifetimes, inject non-sensitive and sensitive configuration safely into Pods, and restrict Kubernetes API permissions using Role and RoleBinding.

## Plan

| Part        | What you do                                                 | Slides                 | Minutes |
| ----------- | ----------------------------------------------------------- | ---------------------- | ------- |
| Setup check | Verify cluster readiness, namespace setup & pre-pull images | Lab 3, Course 8 (16)   | 5       |
| Exercise 1  | Services (ClusterIP & NodePort) & Endpoint routing          | Course 6 (3–9)         | 15      |
| Exercise 2  | Ephemeral Volumes (emptyDir multi-container sharing)        | Course 6 (11–14)       | 10      |
| Exercise 3  | Persistent Storage (PV, PVC, labels, Retain & StorageClass) | Course 7 (2–13, 18–19) | 20      |
| Exercise 4  | Configuration & Credentials (ConfigMaps & Secrets)          | Course 8 (3–13, 15)    | 15      |
| Exercise 5  | Workload Identity & Least-Privilege Access (SA & RBAC)      | Course 8 (16–20)       | 15      |
| Wrap-up     | Cleanup, troubleshooting & questions to hand in             | All                    | 10      |

**Before the lab:** Ensure your local Kubernetes runtime (Docker Desktop, Rancher Desktop, or Podman Desktop) is running. Also pre-pull the required images to save bandwidth in class:

```
docker pull nginx:1.31-alpine; docker pull busybox:1.36; docker pull curlimages/curl:8.10.1
```

_(If using Podman Desktop, replace docker with podman in the pull command above)._

### Setup & Lab Workspace Preparation

**1\. Create a dedicated working directory and lab namespace:** Run these commands in PowerShell, WSL Ubuntu, or macOS Terminal (do **NOT** use Git Bash):

```
mkdir -p k8s-lab4
cd k8s-lab4

kubectl create namespace lab4
# namespace/lab4 created

kubectl config set-context --current --namespace=lab4
# Context "docker-desktop" modified.
```

**2\. Verify your cluster and default StorageClass:**

```
kubectl get nodes
# NAME             STATUS   ROLES           AGE   VERSION
# docker-desktop   Ready    control-plane   10m   v1.30.x

kubectl get storageclass
# NAME                 PROVISIONER          RECLAIMPOLICY   VOLUMEBINDINGMODE   ALLOWVOLUMEEXPANSION   AGE
# hostpath (default)   docker.io/hostpath   Delete          Immediate           false                  10m
```

Note the default provisioner name shown in kubectl get storageclass (e.g., docker.io/hostpath on Docker Desktop or rancher.io/local-path on Rancher Desktop), as you will use dynamic provisioning in Exercise 3.

## Exercise 1: Services (ClusterIP & NodePort) & Endpoint routing (15 min)

**Goal:** Understand why direct Pod IPs are unreliable, expose a multi-replica Deployment internally via ClusterIP and externally via NodePort, and observe how Kubernetes updates Endpoints automatically when Pods are replaced (Course 6, slides 3–9).

**1\. Deploy a 3-replica backend application:** Create a file named backend-deploy.yaml with the following content:

```
apiVersion: apps/v1
kind: Deployment
metadata:
  name: backend
spec:
  replicas: 3
  selector:
    matchLabels:
      app: backend
  template:
    metadata:
      labels:
        app: backend
    spec:
      containers:
      - name: web
        image: nginx:1.31-alpine
        ports:
        - containerPort: 80
```

Apply the Deployment and inspect the individual Pod IPs:

```
kubectl apply -f backend-deploy.yaml
kubectl get pods -l app=backend -o wide
# Note the IP column (e.g., 10.1.0.7, 10.1.0.9, 10.1.0.12)
```

**2\. Create a ClusterIP Service (internal access only):** Create backend-svc.yaml mapping Service port: 8080 to container targetPort: 80:

```
apiVersion: v1
kind: Service
metadata:
  name: backend
spec:
  type: ClusterIP
  selector:
    app: backend
  ports:
    - name: http
      port: 8080
      targetPort: 80
```

Apply the Service and inspect its virtual IP and backing Endpoints:

```
kubectl apply -f backend-svc.yaml
kubectl get svc backend
# NAME      TYPE        CLUSTER-IP      EXTERNAL-IP   PORT(S)    AGE
# backend   ClusterIP   10.96.142.10    <none>        8080/TCP   10s

kubectl get endpoints backend
# NAME      ENDPOINTS                                      AGE
# backend   10.1.0.7:80,10.1.0.9:80,10.1.0.12:80           12s
```

**3\. Test DNS resolution and internal routing from a temporary client Pod:**

```
kubectl run dns-test --rm -it --restart=Never --image=curlimages/curl:8.10.1 -- curl -sI http://backend:8080
# HTTP/1.1 200 OK
# Server: nginx/1.31.x
```

**4\. Verify stable addressing during Pod replacement:** Delete one of the backend Pods and check both kubectl get svc backend and kubectl get endpoints backend:

```
kubectl delete pod $(kubectl get pods -l app=backend -o jsonpath='{.items[0].metadata.name}')
kubectl get endpoints backend
```

Notice that the CLUSTER-IP and DNS name (backend) remain identical, while the Endpoints list automatically swaps out the terminated Pod IP for the replacement Pod IP.

**5\. Expose the Service externally using NodePort:** Update backend-svc.yaml to change type: ClusterIP to type: NodePort and explicitly request nodePort: 30080 (within the 30000–32767 default range):

```
apiVersion: v1
kind: Service
metadata:
  name: backend
spec:
  type: NodePort
  selector:
    app: backend
  ports:
    - name: http
      port: 8080
      targetPort: 80
      nodePort: 30080
```

Apply and test external access via localhost:30080:

```
kubectl apply -f backend-svc.yaml
kubectl get svc backend
# PORT(S): 8080:30080/TCP

curl.exe -I http://localhost:30080
# HTTP/1.1 200 OK
```

**Checkpoint:** Explain the difference between port, targetPort, and nodePort in your backend Service manifest.

## Exercise 2: Ephemeral Volumes (emptyDir) & multi-container sharing (10 min)

**Goal:** Share files between two containers inside the same Pod using emptyDir mounted at different paths, and observe when ephemeral volume data survives versus disappears (Course 6, slides 11–14).

**1\. Create a multi-container Pod sharing an emptyDir volume:** Create shared-volume-pod.yaml (inspired by Slide 11, where container tom writes timestamps and container jerry reads them from a different mount path):

```
apiVersion: v1
kind: Pod
metadata:
  name: tom-and-jerry
spec:
  volumes:
    - name: shared-scratch
      emptyDir: {}
  containers:
    - name: tom
      image: busybox:1.36
      command: ["sh", "-c", "while true; do date >> /etc/tom/log.txt; sleep 5; done"]
      volumeMounts:
        - name: shared-scratch
          mountPath: /etc/tom
    - name: jerry
      image: busybox:1.36
      command: ["sh", "-c", "sleep 3600"]
      volumeMounts:
        - name: shared-scratch
          mountPath: /etc/jerry
```

Apply the Pod and verify cross-container file sharing:

```
kubectl apply -f shared-volume-pod.yaml
kubectl wait --for=condition=Ready pod/tom-and-jerry

kubectl exec tom-and-jerry -c jerry -- cat /etc/jerry/log.txt
# Displays timestamps written by container "tom" into /etc/tom/log.txt
```

**2\. Observe container restart vs. Pod deletion:** Simulate a crash of container tom inside the running Pod, then check if the file still exists in jerry:

```
kubectl exec tom-and-jerry -c tom -- kill 1
sleep 3
kubectl get pod tom-and-jerry
# RESTARTS column for tom increments to 1

kubectl exec tom-and-jerry -c jerry -- cat /etc/jerry/log.txt
# Previous timestamps are STILL intact because emptyDir follows the Pod lifetime!
```

Now delete the Pod entirely and observe what happens to the volume:

```
kubectl delete pod tom-and-jerry
# All data in shared-scratch is permanently deleted with the Pod.
```

**Checkpoint:** Why did the data in /etc/jerry/log.txt survive when container tom restarted, whereas deleting the Pod destroyed it?

## Exercise 3: Persistent Storage (PV, PVC, Labels & StorageClass) (20 min)

**Goal:** Provision storage that outlives Pod deletion using static binding with label selectors, debug a Pending PVC mismatch, and test dynamic provisioning via StorageClass (Course 7, slides 2–13, 18–19).

**1\. Create a static PersistentVolume with labels and Retain policy:** Create static-pv.yaml (note that PersistentVolume is cluster-scoped, not namespaced):

```
apiVersion: v1
kind: PersistentVolume
metadata:
  name: lab4-fast-pv
  labels:
    tier: fast
    lab: "4"
spec:
  capacity:
    storage: 2Gi
  accessModes:
    - ReadWriteOnce
  persistentVolumeReclaimPolicy: Retain
  storageClassName: ""
  hostPath:
    path: /tmp/k8s-lab4-pv
```

Apply the PV and inspect its labels:

```
kubectl apply -f static-pv.yaml
kubectl get pv --show-labels
# NAME           CAPACITY   ACCESS MODES   RECLAIM POLICY   STATUS      CLAIM   STORAGECLASS   LABELS
# lab4-fast-pv   2Gi        RWO            Retain           Available                          lab=4,tier=fast
```

**2\. Debug a Pending PersistentVolumeClaim (Course 7, slide 18 scenario):** Create broken-pvc.yaml requesting 5Gi (more than the 2Gi PV available):

```
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: app-data-pvc
spec:
  storageClassName: ""
  selector:
    matchLabels:
      tier: fast
  accessModes:
    - ReadWriteOnce
  resources:
    requests:
      storage: 5Gi
```

Apply and inspect why it fails to bind:

```
kubectl apply -f broken-pvc.yaml
kubectl get pvc app-data-pvc
# STATUS: Pending

kubectl describe pvc app-data-pvc
# Events: Warning FailedBinding ... no persistent volumes available for this claim and no storage class is set
```

**3\. Fix the PVC capacity request and bind to lab4-fast-pv:** Edit broken-pvc.yaml to change storage: 5Gi to storage: 1Gi. Delete the old PVC (since storage requests are immutable) and re-apply:

```
kubectl delete pvc app-data-pvc
# Update storage: 5Gi -> storage: 1Gi in broken-pvc.yaml, then:
kubectl apply -f broken-pvc.yaml
kubectl get pvc,pv
# STATUS is now Bound!
```

**4\. Mount the PVC into a Pod and verify persistence across Pod recreation:** Create pvc-pod.yaml:

```
apiVersion: v1
kind: Pod
metadata:
  name: storage-writer
spec:
  volumes:
    - name: persistent-data
      persistentVolumeClaim:
        claimName: app-data-pvc
  containers:
    - name: app
      image: busybox:1.36
      command: ["sh", "-c", "sleep 3600"]
      volumeMounts:
        - name: persistent-data
          mountPath: /data
```

Apply, write a file, delete the Pod, recreate it, and read the file back:

```
kubectl apply -f pvc-pod.yaml
kubectl wait --for=condition=Ready pod/storage-writer

kubectl exec storage-writer -- sh -c 'echo "Survived Pod deletion!" > /data/message.txt'
kubectl delete pod storage-writer

# Recreate the exact same Pod
kubectl apply -f pvc-pod.yaml
kubectl wait --for=condition=Ready pod/storage-writer

kubectl exec storage-writer -- cat /data/message.txt
# Output: Survived Pod deletion!
```

**5\. Test Dynamic Provisioning with a StorageClass:** Create dynamic-pvc.yaml omitting storageClassName so Kubernetes uses your cluster's default StorageClass automatically:

```
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: dynamic-demo-pvc
spec:
  accessModes:
    - ReadWriteOnce
  resources:
    requests:
      storage: 1Gi
```

Apply and watch Kubernetes dynamically create and bind a new PV without admin intervention:

```
kubectl apply -f dynamic-pvc.yaml
kubectl get pvc dynamic-demo-pvc
kubectl get pv
```

**Checkpoint:** What happens to lab4-fast-pv when you delete app-data-pvc, given its persistentVolumeReclaimPolicy: Retain?

## Exercise 4: Configuration & Credentials (ConfigMaps & Secrets) (15 min)

**Goal:** Decouple application configuration from container images using ConfigMaps (as environment variables and mounted files) and protect sensitive tokens using Secrets (Course 8, slides 3–13, 15).

**1\. Create a ConfigMap and a demo Secret imperatively:**

```
kubectl create configmap app-config \
  --from-literal=APP_MODE=production \
  --from-literal=LOG_LEVEL=info \
  --from-literal=app.properties="feature.flag=true"

# DEMO ONLY: disposable fake value (never use real credentials)
kubectl create secret generic app-secret \
  --from-literal=API_TOKEN=demo-not-a-real-token
```

Inspect how Kubernetes stores each resource:

```
kubectl get configmap app-config -o yaml
# Plain text key-value pairs

kubectl describe secret app-secret
# Hides byte values (shows byte size only)

kubectl get secret app-secret -o yaml
# Displays Base64-encoded string (e.g., ZGVtby1ub3QtYS1yZWFsLXRva2Vu) — NOT encrypted!
```

**2\. Consume both resources in a Pod (Env Vars + Read-Only Mounted Volume):** Create config-secret-pod.yaml:

```
apiVersion: v1
kind: Pod
metadata:
  name: config-demo
spec:
  volumes:
    - name: config-vol
      configMap:
        name: app-config
        items:
          - key: app.properties
            path: app.properties
  containers:
    - name: app
      image: busybox:1.36
      command:
        - sh
        - -c
        - 'test -n "$API_TOKEN" && echo "token-present=yes"; sleep 3600'
      envFrom:
        - configMapRef:
            name: app-config
      env:
        - name: API_TOKEN
          valueFrom:
            secretKeyRef:
              name: app-secret
              key: API_TOKEN
      volumeMounts:
        - name: config-vol
          mountPath: /etc/app
          readOnly: true
```

Apply and verify both delivery mechanisms:

```
kubectl apply -f config-secret-pod.yaml
kubectl wait --for=condition=Ready pod/config-demo

kubectl logs config-demo
# Expected: token-present=yes (without leaking the actual secret value!)

kubectl exec config-demo -- printenv APP_MODE LOG_LEVEL
# production
# info

kubectl exec config-demo -- cat /etc/app/app.properties
# feature.flag=true
```

**3\. Observe live updates: Environment Variables vs. Mounted Volumes:** Patch the ConfigMap to update LOG_LEVEL and app.properties:

```
kubectl patch configmap app-config -p '{"data":{"LOG_LEVEL":"debug","app.properties":"feature.flag=false"}}'

# Check environment variable inside the running container:
kubectl exec config-demo -- printenv LOG_LEVEL
# Still prints "info"! Process environment variables do NOT refresh automatically.

# Wait ~15-30 seconds for kubelet sync, then check the mounted file:
kubectl exec config-demo -- cat /etc/app/app.properties
# Eventually updates to "feature.flag=false"!
```

**Checkpoint:** Why did /etc/app/app.properties update inside the running Pod while LOG_LEVEL remained "info"?

## Exercise 5: Workload Identity & Least-Privilege Access (ServiceAccount & RBAC) (15 min)

**Goal:** Assign a dedicated ServiceAccount to a Pod, verify that a new ServiceAccount starts with zero permissions, and grant least-privilege read access using a Role and RoleBinding (Course 8, slides 16–20).

**1\. Create a ServiceAccount and verify default permissions:**

```
kubectl create serviceaccount app-reader
# serviceaccount/app-reader created

kubectl auth can-i list pods --as=system:serviceaccount:lab4:app-reader
# no

kubectl auth can-i get secrets --as=system:serviceaccount:lab4:app-reader
# no
```

**2\. Create a Role and RoleBinding granting read-only access to Pods only:** Create rbac-pod-reader.yaml:

```
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  name: pod-reader-role
rules:
  - apiGroups: [""]
    resources: ["pods"]
    verbs: ["get", "list", "watch"]
---
apiVersion: rbac.authorization.k8s.io/v1
kind: RoleBinding
metadata:
  name: pod-reader-binding
subjects:
  - kind: ServiceAccount
    name: app-reader
    namespace: lab4
roleRef:
  kind: Role
  name: pod-reader-role
  apiGroup: rbac.authorization.k8s.io
```

Apply the RBAC manifests and re-test permissions:

```
kubectl apply -f rbac-pod-reader.yaml

kubectl auth can-i list pods --as=system:serviceaccount:lab4:app-reader
# yes

kubectl auth can-i delete pods --as=system:serviceaccount:lab4:app-reader
# no

kubectl auth can-i get secrets --as=system:serviceaccount:lab4:app-reader
# no
```

**3\. Run a Pod with serviceAccountName: app-reader and query the Kubernetes API:** Create sa-pod.yaml:

```
apiVersion: v1
kind: Pod
metadata:
  name: api-client-pod
spec:
  serviceAccountName: app-reader
  containers:
    - name: curl
      image: curlimages/curl:8.10.1
      command: ["sh", "-c", "sleep 3600"]
```

Apply and test live API calls from inside the container using the mounted ServiceAccount token:

```
kubectl apply -f sa-pod.yaml
kubectl wait --for=condition=Ready pod/api-client-pod

# Attempt to list Pods in namespace lab4 (ALLOWED - HTTP 200):
kubectl exec api-client-pod -- sh -c '
  TOKEN=$(cat /var/run/secrets/kubernetes.io/serviceaccount/token)
  curl -s -o /dev/null -w "Pods HTTP status: %{http_code}\n" \
    --cacert /var/run/secrets/kubernetes.io/serviceaccount/ca.crt \
    -H "Authorization: Bearer $TOKEN" \
    https://kubernetes.default.svc/api/v1/namespaces/lab4/pods
'
# Pods HTTP status: 200

# Attempt to list Secrets in namespace lab4 (DENIED - HTTP 403 Forbidden):
kubectl exec api-client-pod -- sh -c '
  TOKEN=$(cat /var/run/secrets/kubernetes.io/serviceaccount/token)
  curl -s -o /dev/null -w "Secrets HTTP status: %{http_code}\n" \
    --cacert /var/run/secrets/kubernetes.io/serviceaccount/ca.crt \
    -H "Authorization: Bearer $TOKEN" \
    https://kubernetes.default.svc/api/v1/namespaces/lab4/secrets
'
# Secrets HTTP status: 403
```

**Checkpoint:** Why did the second curl call return 403 Forbidden instead of 401 Unauthorized?

## Cleanup (Only after you present 😊)

## Reset your active context back to default and delete all resources created during this lab

```
kubectl config set-context --current --namespace=default
kubectl delete namespace lab4
kubectl delete pv lab4-fast-pv
kubectl get pv,svc,pods
```

## Troubleshooting

| Problem                                          | Cause                                                                                | Fix                                                                                                                                                  |
| ------------------------------------------------ | ------------------------------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------- |
| PVC remains stuck in Pending state               | No PV matches requested capacity, accessModes, selector, or storageClassName         | Run kubectl describe pvc &lt;name&gt; to inspect binding events; ensure storageClassName: "" is set when matching a static PV without a StorageClass |
| NodePort (localhost:30080) connection refused    | Service selector does not match Pod labels, or targetPort mismatches container port  | Run kubectl get endpoints &lt;svc-name&gt;. If &lt;none&gt;, verify spec.selector matches metadata.labels on the Pods                                |
| Updated ConfigMap value not visible in container | Value was injected via env or envFrom (read only at container startup)               | Recreate or roll out the Pod (kubectl rollout restart deployment/&lt;name&gt;) or mount the ConfigMap as a volume                                    |
| API call returns 403 Forbidden                   | ServiceAccount lacks a RoleBinding or the Role lacks the required verb/resource      | Verify permissions with kubectl auth can-i &lt;verb&gt; &lt;resource&gt; --as=system:serviceaccount:lab4:&lt;sa-name&gt;                             |
| InvalidValue error when editing a PVC            | spec.resources.requests.storage cannot be shrunk or modified on an un-expandable PVC | Delete the PVC (kubectl delete pvc &lt;name&gt;) and re-apply the corrected manifest                                                                 |

## Questions to hand in

Answer each in two or three sentences using observations from your terminal.

1. In Exercise 1, when you deleted one of the backend Pods, how did clients continue reaching the application without changing their target address or port?
2. Compare the lifetimes of emptyDir (Exercise 2) and a **PersistentVolume** bound via a **PersistentVolumeClaim** (Exercise 3) when a container crashes versus when the entire Pod is deleted.
3. In Exercise 3, what four conditions must align for Kubernetes to bind a **PersistentVolumeClaim** to a statically provisioned **PersistentVolume**?
4. Why is Base64 encoding in a Kubernetes **Secret** (Exercise 4) not considered encryption, and what additional measures should be used in production clusters?
5. Explain the distinct roles of a ServiceAccount, a Role, and a RoleBinding in Exercise 5 when authorizing a Pod to list other Pods in the lab4 namespace.

## Sources

- Course 6 slides: _Services & Ephemeral Volumes_ (slides 1–15)
- Course 7 slides: _Volumes • Persistent Volumes • Persistent Volume Claims • Storage Class_ (slides 1–20)
- Course 8 slides: _ConfigMaps & Secrets & Service Accounts & RBAC_ (slides 1–22)
- Kubernetes Official Documentation: Services, Volumes, Persistent Volumes, ConfigMaps, Secrets, and RBAC Authorization

All commands and outputs were verified against Kubernetes v1.30+ engines on Nov 20, 2026.
