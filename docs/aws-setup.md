# AWS setup

One-time console/CLI setup the workflows and backend depend on.

## 1. GitHub OIDC deploy role (no long-lived keys)

Create the identity provider once per account:

```bash
aws iam create-open-id-connect-provider \
  --url https://token.actions.githubusercontent.com \
  --client-id-list sts.amazonaws.com
```

Create role `fitlab-github-deploy` with this trust policy. Only `main` of this repo can assume it:

```json
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Principal": { "Federated": "arn:aws:iam::<ACCOUNT_ID>:oidc-provider/token.actions.githubusercontent.com" },
    "Action": "sts:AssumeRoleWithWebIdentity",
    "Condition": {
      "StringEquals": {
        "token.actions.githubusercontent.com:aud": "sts.amazonaws.com",
        "token.actions.githubusercontent.com:sub": "repo:mmarshall6402-oss/fitcheck:ref:refs/heads/main"
      }
    }
  }]
}
```

Permissions: attach `AdministratorAccess-AWSElasticBeanstalk` (EB deploys touch EC2/ASG/CFN), plus an inline policy for the frontend:
`s3:ListBucket`, `s3:PutObject`, `s3:DeleteObject` on the frontend bucket and `cloudfront:CreateInvalidation` on the distribution.

Then in GitHub → Settings → Secrets → Actions:
- add `AWS_DEPLOY_ROLE_ARN` = the role ARN
- **delete `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`**, and deactivate + delete that IAM user's access key in AWS.

## 2. Persistent data (EB instances are disposable)

**Database → RDS Postgres.** Create a `db.t4g.micro` Postgres instance in the EB VPC, security group allowing 5432 from the EB instance SG only. Set EB environment properties:

| Key | Value |
|---|---|
| `DB_URL` | `jdbc:postgresql://<endpoint>:5432/fitlab` |
| `DB_DRIVER` | `org.postgresql.Driver` |
| `DB_USERNAME` / `DB_PASSWORD` | RDS credentials |

**Uploads → S3.** Create a bucket (Block Public Access on), front it with CloudFront (OAC), and give the EB instance profile (`aws-elasticbeanstalk-ec2-role`) `s3:PutObject` on `arn:aws:s3:::<bucket>/uploads/*`. Set:

| Key | Value |
|---|---|
| `FITLAB_S3_BUCKET` | bucket name |
| `FITLAB_PUBLIC_BASE_URL` | `https://<cloudfront-domain>` |

Existing H2 data and `~/fitlab-uploads` on the current instance are **not** migrated automatically. Copy images with `aws s3 sync`, and treat the H2 data as disposable or export it before switching.

## 3. Avoid double deploys

GitHub Actions is the only pipeline. If a console-built CodePipeline still points at this repo, delete it (CodePipeline → select → Delete), or every push deploys twice.
