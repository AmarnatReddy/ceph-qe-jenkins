/**
 * Write ceph-qe-zypper configs/credentials.yaml from Jenkins secrets.
 *
 * Must be called inside dir('ceph-qe-zypper') (or parameters.checkoutDir).
 *
 * Uses:
 *   - env.IBM_CLOUD_API_KEY (+ optional COS HMAC env vars)
 *   - SSH private key (IBM Cloud ci-user-rsa-fips), in order:
 *       1) agent /data/jenkins/configs/ceph-qe-sa-svc-fips
 *       2) Jenkins file credential ceph-qe-sa-svc-fips (Casc readFileBase64)
 *   - RHSM: Jenkins usernamePassword credential rh-cdn-access (Red Hat CDN)
 *   - optional params.SSH_PUBLIC_KEY / env for ssh_authorized_keys
 *
 * Do not use vmLoginAccessKey / sshUserPrivateKey for this OpenSSH key
 * (Casc text privateKey often binds as 0 bytes).
 */
def call(Map parameters = [:]) {
    def checkoutDir = (parameters.checkoutDir ?: 'ceph-qe-zypper').toString()
    def agentFipsCandidates = [
        '/data/jenkins/configs/ceph-qe-sa-svc-fips',
    ]

    withCredentials([
        usernamePassword(
            credentialsId: 'rh-cdn-access',
            usernameVariable: 'RH_CDN_USER',
            passwordVariable: 'RH_CDN_PASS',
        )
    ]) {
        dir(checkoutDir) {
            sh 'mkdir -p configs .ci-ssh'

            def sshKeyAbs
            def sshPubAbs = ''
            def sshSource
            def agentFipsKey = agentFipsCandidates.find { fileExists(it) }

            if (agentFipsKey) {
                def agentFipsPub = "${agentFipsKey}.pub"
                sshKeyAbs = agentFipsKey
                sshPubAbs = fileExists(agentFipsPub) ? agentFipsPub : ''
                sshSource = agentFipsKey
                // Private key must be mode 600 or ssh-keygen / Paramiko reject it.
                sh """
                    chmod 600 '${agentFipsKey}'
                    ssh-keygen -y -f '${agentFipsKey}' >/dev/null
                """
                echo "SSH private key: agent ${agentFipsKey}"
            } else {
                withCredentials([
                    file(
                        credentialsId: 'ceph-qe-sa-svc-fips',
                        variable: 'SCALE_SSH_KEY',
                    )
                ]) {
                    def sshKeyRel = '.ci-ssh/ceph_qe_sa_svc_fips'
                    sshKeyAbs = "${env.WORKSPACE}/${checkoutDir}/${sshKeyRel}"
                    sshPubAbs = "${sshKeyAbs}.pub"
                    sh """
                        cp "\${SCALE_SSH_KEY}" '${sshKeyRel}'
                        chmod 600 '${sshKeyRel}'
                        if [ ! -s '${sshKeyRel}' ]; then
                          echo "ERROR: file credential ceph-qe-sa-svc-fips staged empty (0 bytes)."
                          exit 2
                        fi
                        ssh-keygen -y -f '${sshKeyRel}' > '${sshKeyRel}.pub'
                        chmod 644 '${sshKeyRel}.pub'
                    """
                    sshSource = 'ceph-qe-sa-svc-fips (file credential)'
                    echo "SSH private key: Jenkins file credential ceph-qe-sa-svc-fips → ${sshKeyAbs}"
                }
            }

            def ibmCloud = [api_key: env.IBM_CLOUD_API_KEY]
            if (env.IBM_COS_HMAC_ACCESS_KEY?.trim()) {
                ibmCloud.cos_hmac_access_key_id = env.IBM_COS_HMAC_ACCESS_KEY
            }
            if (env.IBM_COS_HMAC_SECRET_KEY?.trim()) {
                ibmCloud.cos_hmac_secret_access_key = env.IBM_COS_HMAC_SECRET_KEY
            }

            def data = [
                accounts: [ibm_qe: [ibmcloud: ibmCloud]],
                ssh_private_key: sshKeyAbs,
                rhel_subscription: [
                    username: env.RH_CDN_USER,
                    password: env.RH_CDN_PASS,
                ],
            ]

            def authorized = []
            def pubKey = (parameters.sshPublicKey ?: params.SSH_PUBLIC_KEY ?: '').toString().trim()
            if (pubKey) {
                authorized << pubKey
            }
            if (sshPubAbs) {
                authorized << sshPubAbs
            }
            if (authorized) {
                data.ssh_authorized_keys = authorized.unique()
            }

            writeYaml(file: 'configs/credentials.yaml', data: data, overwrite: true)
            sh 'chmod 600 configs/credentials.yaml'
            echo "Wrote configs/credentials.yaml (IBM + SSH from ${sshSource} + rhel_subscription from rh-cdn-access)"
        }
    }
}
