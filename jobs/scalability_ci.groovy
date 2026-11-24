// Scalability focus group. Suites come from metadata/<release>/scalability.yaml.
// SUITE picks one entry. A run does not deploy the other suite.

def jobsConfiguration = []

jobsConfiguration.add([
    "name": "scalability/scale-umbrella-agent-ci",
    "displayName": "Scale - Umbrella - Cephadm Agent Regression",
    "prefix": "scale-agent",
    "metadataJob": "cephadm_agent",
    "fg": ["scalability"],
    "logLevel": ["ERROR", "INFO", "DEBUG"],
    "vpc": ["vpc-scale-tokyo"],
    "buildVersion": ["10.0"],
    "rhelVersion": ["rhel-10", "rhel-9"],
    "release": ["stable"],
    "buildType": ["IBM"]
])

jobsConfiguration.add([
    "name": "scalability/scale-tentacle-nfs-mds-ci",
    "displayName": "Scale - Tentacle - CephFS NFS MDS 10 Node",
    "prefix": "scale-nfs-mds",
    "metadataJob": "cephfs_nfs",
    "fg": ["scalability"],
    "logLevel": ["ERROR", "INFO", "DEBUG"],
    "vpc": ["vpc-scale-tokyo"],
    "buildVersion": ["9.2", "9.1", "9.0"],
    "rhelVersion": ["rhel-10", "rhel-9"],
    "release": ["stable"],
    "buildType": ["IBM"]
])

// Same names as metadata/<release>/scalability.yaml. First entry is the job default.
def scaleSuites = [
    "cephfs_nfs": "Test Scale CephFS NFS MDS 10 Node Spec Deploy",
    "cephadm_agent": "Test Scale Tier-3 Cephadm Agent Scale Regression 151 Hosts"
]

folder("scalability") {
    displayName("Scalability")
    description("Agent and CephFS/NFS scale jobs. Metadata: metadata/<release>/scalability.yaml")
}

for (jobConfig in jobsConfiguration) {
    def job = pipelineJob(jobConfig.name) {
        displayName(jobConfig.displayName)

        definition {
            cpsScm {
                scm {
                    git {
                        remote {
                            url("https://github.com/ibmstorage/ceph-qe-jenkins.git")
                            credentials("ceph-qe-sa-pat")
                        }
                        branch("*/main")
                    }
                }
                scriptPath("jobs/pipelines/scalability_ci/Jenkinsfile")
                lightweight(false)
            }

            parameters {
                choiceParam("CLOUD_TYPE", ["ibmc"], "IBM Cloud only. The suite conf is an IBM VPC cluster.")
                stringParam("PREFIX", jobConfig.prefix, "Prefix for instance name")
                choiceParam(
                    "SUITE",
                    [scaleSuites[jobConfig.metadataJob]] + scaleSuites.values().findAll { it != scaleSuites[jobConfig.metadataJob] },
                    "One suite from metadata/<release>/scalability.yaml. Other suites are not deployed."
                )
                choiceParam("FG", jobConfig.fg, "Ceph Component")
                stringParam("CEPHCI_REPO", "https://github.com/red-hat-storage/cephci.git", "Ceph CI git repo")
                stringParam("BRANCH", "main", "Ceph CI git branch")
                choiceParam("LOG_LEVEL", jobConfig.logLevel , "Ceph CI log level")
                choiceParam("BUILD_VERSION", jobConfig.buildVersion, "Ceph Version")
                choiceParam("RHEL_VERSION", jobConfig.rhelVersion, "RHEL OS Version")
                choiceParam("BUILD_TYPE", jobConfig.buildType , "IBM build")
                choiceParam("RELEASE", jobConfig.release, "Release type")
                stringParam("REPO", "", "Repository for RPM builds")
                stringParam("HOTFIX_REPO", "", "Hotfix repo")
                stringParam("CONTAINER_IMAGE", "", "Container image URL")
                stringParam("INVENTORY", "", "Ceph CI Inventory file name")

                choiceParam("VM_FLAVOR", ["bx2-2x8", "cx2-4x8", "cx2-8x16"], "IBM Cloud VM profile")

                booleanParam("ENABLE_FIREWALL", false, "Enable firewall")
                booleanParam("SKIP_SUBSCRIPTION", true, "Disable registering VMs with RHEL CDN")
                booleanParam("SKIP_SOS_REPORT", true, "Uncheck to enable SOS Report collection")
                stringParam("CUSTOM_CONFIG", "", "Custom configs with comma separated 'key=value' values")
                stringParam("CUSTOM_IMAGES", "", "Custom images with comma separated values")
                stringParam("ADDITIONAL_ARGS", "", "Additional cephci arguments with comma separated 'key=value' values")
                choiceParam("VPC_NAME", jobConfig.vpc, "IBM Cloud VPC to create/destroy resources")
                stringParam("EMAIL_ADDRESS", "ibm-ceph-qe-devops-alerts@wwpdl.vnet.ibm.com", "Email Address")
            }
        }
    }
}
