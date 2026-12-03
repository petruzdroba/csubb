Difference between `port, targetPort, nodePort`:
- port: internal port for pods to access a service (*defined within*)
- targetPort: port on the Pods to which the services routes the traffic to (*forwards it*)
- nodePort: allows external traffic to reach the service inside

Why did the data in `/etc/jerry/log.txt` survive when tom restarted but not when the pod got killed ?
- Its shared between containers and as long as one is alive, emptyDir belongs to the Pod, deleting the Pod deltees the emptyDir

Dat in `lab4-fast-pv` with policy: Reclaim, what happends after we delete app-data-pvc, data will remain intact, if we recalaim it we can make a new pvc that matches to use it1

Why did `app.properties` update and `LOG_LEVEL` did not ?
- app.properties in mounted as "volume"
- LOG_LEVEL is an environment variable loaded when conatiner started running 


Why 403 and not 401: 
- Because token is valid but the request is not






1. clients get the `backend` , clients dont connect to pod ip, but to 8080, service reroutes to any target available pods (reroutes as in if pod is killed, those who used it get rerouted)
2. emptyDir belongs to the Pod, so when it crashes, anything in it is gone( survives if pod dosent rash but one container crashes). PV + PVC is separate from pod, but it is for storage provider (if data in it survives depends only on its policy)
3. same capacity, access modes, storage class, selctor must match
4. Because base64 can be decoded easily, you just count ts
5. 